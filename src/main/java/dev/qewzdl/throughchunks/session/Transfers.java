package dev.qewzdl.throughchunks.session;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;
import dev.qewzdl.throughchunks.chunk.ChunkBounds;
import dev.qewzdl.throughchunks.network.Transition;
import dev.qewzdl.throughchunks.teleport.*;
import java.util.*;

public final class Transfers {
    private final GameSession session;
    private final Random random = new Random();
    private ChunkSearch search;
    private long preloadAt;
    private long departure = -1;

    Transfers(GameSession session) {
        this.session = session;
        invalidate();
    }

    public boolean random(ServerPlayer player) {
        var config = session.config();
        var current = session.active();
        if (!session.available(player) || current == null || !config.allowRandomTeleport()
                || current.dimension() != player.level().dimension()
                || !session.gate.canRequest(System.currentTimeMillis(), session.state.readyAt())) {
            int left = session.remaining();
            if (left > 0) GameSession.notify(player, "cooldown", (left + 999) / 1000);
            else GameSession.notify(player, "unavailable");
            return false;
        }
        session.refresh();
        if (config.enableTeleportVoting()) {
            var result = session.vote.press(player.getUUID(), player.getName().getString(), session.elapsed(),
                    config.teleportVoteDurationSeconds());
            if (result == TeleportVote.Result.IGNORED) return false;
            if (result != TeleportVote.Result.PASSED) {
                if (result == TeleportVote.Result.CANCELLED) session.announce("vote.ended");
                session.syncVotes();
                return true;
            }
        }
        return start(search == null ? randomSearch() : search);
    }

    private ChunkSearch randomSearch() {
        var config = session.config();
        var current = session.active();
        var level = session.server.getLevel(current.dimension());
        return new ChunkSearch(level, TeleportCause.RANDOM, session.revision(),
                () -> RandomChunkSelector.next(current.bounds(), config.minimumTeleportDistanceChunks(),
                        config.maximumTeleportDistanceChunks(), random), config.maximumSearchAttempts(),
                config.teleportPreloadRadius());
    }

    public boolean set(ChunkBounds chunk) {
        var current = session.active();
        return current != null && chunk.valid() && !session.team().isEmpty()
                && start(new ChunkSearch(session.server.getLevel(current.dimension()), TeleportCause.ADMIN,
                session.revision(), () -> chunk, 1, 0));
    }

    void initialize(ServerLevel level, ChunkBounds origin) {
        if (session.searching()) return;
        if (land(level, origin, null, session.team(), null)) {
            session.commit(level, origin, TeleportCause.INITIAL_SPAWN);
            session.sync();
        } else {
            start(new ChunkSearch(level, TeleportCause.INITIAL_SPAWN, session.revision(),
                    ChunkSearch.nearest(origin), 256, 0));
        }
    }

    private boolean start(ChunkSearch request) {
        if (!session.gate.begin(System.currentTimeMillis(), request.cause == TeleportCause.RANDOM,
                session.state.readyAt())) return false;
        if (search != null && search != request) search.close();
        search = request;
        session.announce("search");
        session.sync();
        return true;
    }

    public int ticketCount() { return search == null ? 0 : search.ticketCount(); }
    public boolean prepared() { return search != null && search.prepared(); }

    void tick(boolean occupied) {
        if (!occupied) {
            if (search != null) reset();
            return;
        }
        boolean background = !session.searching();
        if (search == null) {
            var config = session.config();
            if (session.active() == null || !config.allowRandomTeleport() || !config.enableTeleportPreloading()
                    || session.elapsed() < preloadAt) return;
            search = randomSearch();
            // A failed speculative search never restarts itself for this chunk.
            preloadAt = Long.MAX_VALUE;
        }
        try {
            if (search.revision != session.revision()) {
                reset();
                return;
            }
            boolean throttle = background && (session.server.getAverageTickTimeNanos() > 45_000_000L
                    || session.server.getTickCount() % 3 != 0);
            if (departure >= 0) {
                if (session.elapsed() - departure >= 250_000_000L) complete();
                return;
            }
            int players = session.participantCount();
            if (search.poll(players, background, throttle) && !background) {
                if (search.cause == TeleportCause.INITIAL_SPAWN) complete();
                else if (!search.canLand(players)) search.close();
                else {
                    departure = session.elapsed();
                    session.transition(Transition.DEPART);
                }
            }
            if (search != null && search.exhausted()) finish(false);
        } catch (RuntimeException e) {
            LoggerFactory.getLogger("throughchunks").error("Chunk search failed", e);
            if (search != null) finish(false);
        }
    }

    private void complete() {
        var chunk = search.chunk();
        if (!search.land(session.team())) {
            finish(false);
            return;
        }
        session.commit(search.level, chunk, search.cause);
        finish(true);
        session.announce("success", chunk.x(), chunk.z());
    }

    private void finish(boolean success) {
        boolean foreground = session.searching();
        search.close();
        if (foreground) session.gate.finish(System.currentTimeMillis(), !success && search.cause == TeleportCause.RANDOM);
        search = null;
        if (foreground) {
            session.sync();
            if (departure >= 0) session.transition(success ? Transition.ARRIVE : Transition.CANCEL);
            if (!success) session.announce("failed");
        }
        departure = -1;
    }

    void invalidate() {
        if (search != null && !session.searching()) finish(false);
        preloadAt = session.elapsed() + session.config().teleportPreloadDelaySeconds() * 1_000_000_000L;
    }

    void reset() {
        if (search != null) finish(false);
        invalidate();
    }

    public boolean pearl(ServerPlayer owner, ServerLevel level, Vec3 hit, long revision) {
        if (!session.config().allowEnderPearlTeleport() || revision != session.revision()) {
            GameSession.notify(owner, "unavailable");
            return false;
        }
        return immediate(owner, level, hit, null, TeleportCause.ENDER_PEARL);
    }

    public boolean portal(ServerPlayer player, TeleportTransition portal) {
        var from = player.level().dimension();
        var to = portal.newLevel().dimension();
        var cause = from == to ? TeleportCause.END_GATEWAY : from == Level.NETHER || to == Level.NETHER
                ? TeleportCause.NETHER_PORTAL : TeleportCause.END_PORTAL;
        return immediate(player, portal.newLevel(), portal.position(), portal, cause);
    }

    boolean returnFromEnd(ServerPlayer player) {
        reset();
        return immediate(player, player.level(), player.position(), null, TeleportCause.END_PORTAL);
    }

    private boolean immediate(ServerPlayer leader, ServerLevel level, Vec3 hit, TeleportTransition portal,
                              TeleportCause cause) {
        if (!session.available(leader) || !session.gate.begin(System.currentTimeMillis(), false, 0)) {
            GameSession.notify(leader, "unavailable");
            return false;
        }
        boolean changed = false;
        try {
            var pos = BlockPos.containing(hit);
            var current = session.active();
            boolean local = current != null && current.dimension() == level.dimension() && current.bounds().contains(pos);
            var target = ChunkBounds.at(pos);
            var team = new ArrayList<ServerPlayer>();
            team.add(leader);
            if (!local) session.team().stream().filter(p -> p != leader).forEach(team::add);
            if (!land(level, target, hit, team, portal)) {
                GameSession.notify(leader, "failed");
                return false;
            }
            if (!local) {
                if (search != null) {
                    search.close();
                    search = null;
                }
                session.commit(level, target, cause);
                changed = true;
                if (cause == TeleportCause.ENDER_PEARL) session.announce("pearl", leader.getDisplayName());
                else session.announce("success", target.x(), target.z());
            }
            return true;
        } finally {
            session.gate.finish(System.currentTimeMillis(), false);
            if (changed) {
                session.sync();
                session.transition(Transition.VANILLA);
            }
        }
    }

    private static boolean land(ServerLevel level, ChunkBounds chunk, Vec3 target, List<ServerPlayer> team,
                                TeleportTransition portal) {
        if (team.isEmpty() || !chunk.valid()) return false;
        var spots = SafePositionFinder.find(level, chunk, target, team.size());
        return GroupTransfer.apply(level, chunk, team, spots, portal);
    }
}
