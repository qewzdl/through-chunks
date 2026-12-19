package dev.qewzdl.throughchunks.session;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;
import dev.qewzdl.throughchunks.chunk.ChunkBounds;
import dev.qewzdl.throughchunks.teleport.*;
import dev.qewzdl.throughchunks.teleport.ChunkSearch.Cause;
import java.util.*;

public final class Transfers {
    private final GameSession session;
    private final Random random = new Random();
    private ChunkSearch search;

    Transfers(GameSession session) { this.session = session; }

    public boolean random(ServerPlayer player) {
        var config = session.config();
        var current = session.active();
        if (!session.available(player) || current == null || !config.allowRandomTeleport()
                || current.dimension() != player.level().dimension()) {
            GameSession.notify(player, "unavailable");
            return false;
        }
        var request = new ChunkSearch(player.level(), Cause.RANDOM,
                () -> RandomChunkSelector.next(current.bounds(), config.minimumTeleportDistanceChunks(),
                        config.maximumTeleportDistanceChunks(), random), config.maximumSearchAttempts());
        if (start(request)) return true;
        int left = session.remaining();
        if (left > 0) GameSession.notify(player, "cooldown", (left + 999) / 1000);
        else GameSession.notify(player, "unavailable");
        return false;
    }

    public boolean set(ChunkBounds chunk) {
        var current = session.active();
        return current != null && chunk.valid() && !session.team().isEmpty()
                && start(new ChunkSearch(session.server.getLevel(current.dimension()), Cause.SET, () -> chunk, 1));
    }

    void initialize(ServerLevel level, ChunkBounds origin) {
        if (session.searching()) return;
        var team = session.team();
        if (land(level, origin, null, team, null)) {
            session.commit(level, origin, false);
            session.sync();
        } else {
            start(new ChunkSearch(level, Cause.START, ChunkSearch.nearest(origin), 256));
        }
    }

    private boolean start(ChunkSearch request) {
        if (!session.gate.begin(System.currentTimeMillis(), request.cause == Cause.RANDOM, session.state.readyAt())) {
            return false;
        }
        search = request;
        session.announce("search");
        session.sync();
        return true;
    }

    public void tick() {
        if (search == null) return;
        try {
            var candidate = search.poll();
            if (candidate != null) {
                var team = session.team();
                if (team.isEmpty()) {
                    cancel();
                    return;
                }
                if (land(search.level, candidate, null, team, null)) {
                    session.commit(search.level, candidate, search.cause == Cause.RANDOM);
                    var level = search.level;
                    finish(true);
                    session.announce("success", candidate.x(), candidate.z());
                    session.celebrate(level, team.getFirst());
                    return;
                }
                search.close();
            }
            if (search.exhausted()) cancel();
        } catch (RuntimeException e) {
            LoggerFactory.getLogger("throughchunks").error("Chunk search failed", e);
            cancel();
        }
    }

    public void cancel() {
        if (search == null) return;
        finish(false);
        session.announce("failed");
    }

    private void finish(boolean success) {
        search.close();
        session.gate.finish(System.currentTimeMillis(), !success && search.cause == Cause.RANDOM);
        search = null;
        session.sync();
    }

    public boolean pearl(ServerPlayer owner, ServerLevel level, Vec3 hit, long revision) {
        if (!session.config().allowEnderPearlTeleport() || revision != session.revision()) {
            GameSession.notify(owner, "unavailable");
            return false;
        }
        return immediate(owner, level, hit, null, true);
    }

    public boolean portal(ServerPlayer player, TeleportTransition portal) {
        return immediate(player, portal.newLevel(), portal.position(), portal, false);
    }

    boolean returnFromEnd(ServerPlayer player) {
        cancel();
        return immediate(player, player.level(), player.position(), null, false);
    }

    private boolean immediate(ServerPlayer leader, ServerLevel level, Vec3 hit, TeleportTransition portal, boolean pearl) {
        if (!session.available(leader) || !session.gate.begin(System.currentTimeMillis(), false, 0)) {
            GameSession.notify(leader, "unavailable");
            return false;
        }
        try {
            var target = ChunkBounds.at(BlockPos.containing(hit));
            var current = session.active();
            boolean local = current != null && current.dimension() == level.dimension() && current.bounds().equals(target);
            var team = new ArrayList<ServerPlayer>();
            team.add(leader);
            if (!local) session.team().stream().filter(p -> p != leader).forEach(team::add);
            if (!land(level, target, hit, team, portal)) {
                GameSession.notify(leader, "failed");
                return false;
            }
            if (!local) {
                session.commit(level, target, false);
                session.celebrate(level, leader);
                if (pearl) session.announce("pearl", leader.getDisplayName());
                else session.announce("success", target.x(), target.z());
            }
            return true;
        } finally {
            session.gate.finish(System.currentTimeMillis(), false);
            session.sync();
        }
    }

    private static boolean land(ServerLevel level, ChunkBounds chunk, Vec3 target, List<ServerPlayer> team,
                                TeleportTransition portal) {
        if (team.isEmpty() || !chunk.valid()) return false;
        var spots = SafePositionFinder.find(level, chunk, target, team.size());
        return GroupTransfer.apply(level, team, spots, portal);
    }
}
