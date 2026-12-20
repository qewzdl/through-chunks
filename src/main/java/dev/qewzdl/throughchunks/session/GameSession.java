package dev.qewzdl.throughchunks.session;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import dev.qewzdl.throughchunks.Messages;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import dev.qewzdl.throughchunks.chunk.ChunkBounds;
import dev.qewzdl.throughchunks.config.ConfigFile;
import dev.qewzdl.throughchunks.config.ServerConfig;
import dev.qewzdl.throughchunks.network.*;
import dev.qewzdl.throughchunks.teleport.TeleportCause;
import java.io.IOException;
import java.util.*;

public final class GameSession {
    final MinecraftServer server;
    final WorldState state;
    final TransferGate gate = new TransferGate();
    final TeleportVote vote = new TeleportVote();
    public final Transfers transfers;
    public final PlayerLifecycle players;
    private final Set<UUID> roster = new HashSet<>();
    private ServerConfig config;
    private long revision;
    private long operation;

    GameSession(MinecraftServer server, WorldState state) {
        this.server = server;
        this.state = state;
        config = ConfigFile.read("throughchunks", ServerConfig.DEFAULT, ServerConfig.class);
        transfers = new Transfers(this);
        players = new PlayerLifecycle(this);
    }

    public void configure(ServerConfig next) throws IOException {
        ConfigFile.save("throughchunks", next);
        apply(next);
    }

    public void reload() {
        apply(ConfigFile.read("throughchunks", ServerConfig.DEFAULT, ServerConfig.class));
    }

    private void apply(ServerConfig next) {
        config = next;
        transfers.reset();
        cancelVote();
        refresh();
        sync();
    }

    public ServerConfig config() { return config; }
    public WorldState.Active active() { return state.active(); }
    public long revision() { return revision; }
    int participantCount() { return roster.size(); }
    public long elapsed() { return state.timer.nanos(); }
    public boolean searching() { return gate.busy(); }

    public boolean participates(ServerPlayer player) {
        return !player.isSpectator() && (!player.isCreative() || config.restrictCreativePlayers());
    }

    boolean available(ServerPlayer player) {
        return participates(player) && player.isAlive() && !player.wonGame && !player.isRemoved()
                && player.connection.isAcceptingMessages();
    }

    public List<ServerPlayer> team() {
        return server.getPlayerList().getPlayers().stream().filter(this::available).toList();
    }

    void refresh() {
        roster.clear();
        for (var player : server.getPlayerList().getPlayers()) {
            if (available(player)) roster.add(player.getUUID());
        }
        state.timer.sample(System.nanoTime(), active() != null && !roster.isEmpty() && !server.isPaused());
        boolean voting = vote.active();
        if (vote.reconcile(roster, elapsed())) {
            if (voting && !vote.active()) announce("vote.ended");
            sync();
        }
    }

    void removeParticipant(UUID id) {
        if (roster.remove(id)) {
            boolean voting = vote.active();
            vote.reconcile(roster, elapsed());
            if (voting) {
                if (!vote.active()) announce("vote.ended");
                syncVotes();
            }
        }
    }

    public void tick() {
        refresh();
        transfers.tick(!roster.isEmpty());
        players.tick();
        if (server.getTickCount() % 200 == 0 && state.timer.running()) {
            state.setDirty();
            var stats = statistics();
            for (var player : team()) {
                if (ServerPlayNetworking.canSend(player, Statistics.TYPE)) ServerPlayNetworking.send(player, stats);
            }
        }
    }

    public void checkpoint() {
        if (state.timer.running()) state.timer.sample(System.nanoTime(), !server.isPaused());
        state.setDirty();
    }

    public void pause() {
        if (state.timer.running()) {
            state.timer.sample(System.nanoTime(), false);
            state.setDirty();
        }
    }

    public void stop() {
        pause();
        transfers.reset();
    }

    public boolean cancelVote() {
        if (!vote.cancel()) return false;
        announce("vote.ended");
        syncVotes();
        return true;
    }

    void commit(ServerLevel level, ChunkBounds chunk, TeleportCause cause) {
        var next = new WorldState.Active(level.dimension(), chunk);
        if (next.equals(active())) return;
        long ready = cause == TeleportCause.RANDOM
                ? System.currentTimeMillis() + config.teleportCooldownSeconds() * 1000L : state.readyAt();
        state.commit(next, ready, cause);
        revision++;
        vote.cancel();
        transfers.invalidate();
        refresh();
    }

    public int remaining() {
        return (int) Math.clamp(state.readyAt() - System.currentTimeMillis(), 0L, 86_400_000L);
    }

    public Statistics statistics() {
        return new Statistics(revision, elapsed(), state.random, state.total, state.timer.running());
    }

    private TeamStatus status(ServerPlayer player) {
        var current = active();
        var chunk = current == null ? new ChunkBounds(0, 0) : current.bounds();
        int flags = (available(player) ? TeamStatus.PARTICIPANT : 0)
                | (config.restrictBlockInteractions() ? TeamStatus.BLOCKS : 0)
                | (config.restrictEntityInteractions() ? TeamStatus.ENTITIES : 0)
                | (config.allowRandomTeleport() ? TeamStatus.RANDOM : 0);
        return new TeamStatus(revision, current == null ? "" : current.dimension().identifier().toString(),
                chunk.x(), chunk.z(), remaining(), searching(), flags);
    }

    void sync() { server.getPlayerList().getPlayers().forEach(this::sync); }

    void sync(ServerPlayer player) {
        if (!ServerPlayNetworking.canSend(player, TeamStatus.TYPE)) return;
        ServerPlayNetworking.send(player, status(player));
        ServerPlayNetworking.send(player, statistics());
        sendVote(player);
    }

    void syncVotes() { team().forEach(this::sendVote); }

    private void sendVote(ServerPlayer player) {
        if (!ServerPlayNetworking.canSend(player, VoteStatus.TYPE)) return;
        int size = roster.size();
        ServerPlayNetworking.send(player, new VoteStatus(revision, vote.id(), vote.initiator(),
                available(player) ? vote.count() : 0, size, TeleportVote.required(size),
                vote.remaining(elapsed()), vote.voted(player.getUUID())));
    }

    void transition(byte stage) {
        if (stage == Transition.DEPART || stage == Transition.VANILLA) operation++;
        var event = new Transition(operation, revision, stage);
        for (var player : team()) {
            if (ServerPlayNetworking.canSend(player, Transition.TYPE)) ServerPlayNetworking.send(player, event);
        }
    }

    static void notify(ServerPlayer player, String key, Object... args) {
        player.sendOverlayMessage(Messages.text("throughchunks." + key, args));
    }

    void announce(String key, Object... args) {
        for (var player : team()) notify(player, key, args);
    }
}
