package dev.qewzdl.throughchunks.session;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import dev.qewzdl.throughchunks.chunk.ChunkBounds;
import dev.qewzdl.throughchunks.config.ConfigFile;
import dev.qewzdl.throughchunks.config.ServerConfig;
import dev.qewzdl.throughchunks.network.TeamStatus;
import java.util.*;

public final class GameSession {
    final MinecraftServer server;
    final WorldState state;
    final TransferGate gate = new TransferGate();
    public final Transfers transfers;
    public final PlayerLifecycle players;
    private ServerConfig config;
    private long revision;

    GameSession(MinecraftServer server, WorldState state) {
        this.server = server;
        this.state = state;
        this.transfers = new Transfers(this);
        this.players = new PlayerLifecycle(this);
        config = load();
    }

    private static ServerConfig load() {
        return ConfigFile.read("throughchunks", ServerConfig.DEFAULT, ServerConfig.class);
    }

    public void reload() {
        config = load();
        transfers.cancel();
        sync();
    }

    public ServerConfig config() { return config; }
    public WorldState.Active active() { return state.active(); }
    public long revision() { return revision; }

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

    void commit(ServerLevel level, ChunkBounds chunk, boolean random) {
        long ready = random ? System.currentTimeMillis() + config.teleportCooldownSeconds() * 1000L : state.readyAt();
        state.update(new WorldState.Active(level.dimension(), chunk), ready);
        revision++;
    }

    public int remaining() {
        return (int) Math.clamp(state.readyAt() - System.currentTimeMillis(), 0L, 86_400_000L);
    }

    public boolean searching() { return gate.busy(); }

    private TeamStatus status(ServerPlayer player) {
        var current = active();
        var chunk = current == null ? new ChunkBounds(0, 0) : current.bounds();
        int flags = (participates(player) ? TeamStatus.PARTICIPANT : 0)
                | (config.restrictBlockInteractions() ? TeamStatus.BLOCKS : 0)
                | (config.restrictEntityInteractions() ? TeamStatus.ENTITIES : 0)
                | (config.allowRandomTeleport() ? TeamStatus.RANDOM : 0);
        return new TeamStatus(current == null ? "" : current.dimension().identifier().toString(),
                chunk.x(), chunk.z(), remaining(), searching(), flags);
    }

    void sync() { server.getPlayerList().getPlayers().forEach(this::sync); }

    void sync(ServerPlayer player) {
        if (ServerPlayNetworking.canSend(player, TeamStatus.TYPE)) ServerPlayNetworking.send(player, status(player));
    }

    static void notify(ServerPlayer player, String key, Object... args) {
        player.sendOverlayMessage(Component.translatable("throughchunks." + key, args));
    }

    void announce(String key, Object... args) {
        for (var player : team()) notify(player, key, args);
    }

    void celebrate(ServerLevel level, ServerPlayer leader) {
        var first = leader.position();
        level.playSound(null, first.x, first.y, first.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.5f, 1f);
        level.sendParticles(ParticleTypes.PORTAL, first.x, first.y + 0.5, first.z, 18, 0.5, 0.5, 0.5, 0.05);
    }
}
