package dev.qewzdl.throughchunks.session;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import dev.qewzdl.throughchunks.Messages;
import dev.qewzdl.throughchunks.network.TeamStatus;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import dev.qewzdl.throughchunks.chunk.ChunkBounds;
import dev.qewzdl.throughchunks.teleport.GroupTransfer;
import dev.qewzdl.throughchunks.teleport.SafePositionFinder;
import java.util.*;

public final class PlayerLifecycle {
    private final GameSession session;
    private final Map<UUID, Integer> handshake = new HashMap<>();
    private final Set<UUID> participating = new HashSet<>();
    private final Map<UUID, Integer> retry = new HashMap<>();

    PlayerLifecycle(GameSession session) { this.session = session; }

    public void leave(ServerPlayer player) {
        session.removeParticipant(player.getUUID());
        handshake.remove(player.getUUID());
        participating.remove(player.getUUID());
        retry.remove(player.getUUID());
    }

    public void join(ServerPlayer player) {
        if (!ServerPlayNetworking.canSend(player, TeamStatus.TYPE)) {
            handshake.putIfAbsent(player.getUUID(), session.server.getTickCount() + 100);
        }
        session.sync(player);
        if (!session.available(player)) return;
        participating.add(player.getUUID());
        if (session.active() == null) {
            session.transfers.initialize(player.level(), ChunkBounds.at(player.blockPosition()));
        } else {
            recover(player, true);
        }
    }

    public void respawn(ServerPlayer old, ServerPlayer player, boolean alive) {
        leave(old);
        if (alive && session.available(player) && session.transfers.returnFromEnd(player)) {
            participating.add(player.getUUID());
        } else {
            join(player);
        }
    }

    public void tick() {
        for (var player : session.server.getPlayerList().getPlayers()) {
            var deadline = handshake.get(player.getUUID());
            if (deadline != null) {
                if (ServerPlayNetworking.canSend(player, TeamStatus.TYPE)) {
                    handshake.remove(player.getUUID());
                    session.sync(player);
                } else if (session.server.getTickCount() >= deadline) {
                    player.connection.disconnect(Messages.text("throughchunks.protocol"));
                    continue;
                }
            }
            if (!session.participates(player)) {
                if (participating.remove(player.getUUID())) session.sync(player);
                continue;
            }
            if (!session.available(player)) continue;
            if (!participating.contains(player.getUUID())) join(player);
            else if (session.active() != null) recover(player, false);
            else if (!session.searching() && session.server.getTickCount() % 100 == 0) join(player);
        }
    }

    private void recover(ServerPlayer player, boolean validate) {
        var active = session.active();
        var level = session.server.getLevel(active.dimension());
        var bounds = active.bounds();
        boolean inside = level == player.level() && bounds.contains(player.getBoundingBox());
        if (inside && !validate && !retry.containsKey(player.getUUID())) return;
        if (inside && SafePositionFinder.safe(level, bounds, player.blockPosition())
                && level.noCollision(player, player.getBoundingBox(), true)) {
            retry.remove(player.getUUID());
            return;
        }
        if (retry.getOrDefault(player.getUUID(), 0) > session.server.getTickCount()) return;
        level.getChunk(bounds.x(), bounds.z());
        Vec3 target = inside ? player.position() : null;
        var spots = SafePositionFinder.find(level, bounds, target, 1);
        if (spots.isEmpty() && target == null) {
            spots = SafePositionFinder.find(level, bounds, new Vec3(bounds.minX() + 8, player.getY(), bounds.minZ() + 8), 1);
        }
        if (!GroupTransfer.apply(level, bounds, List.of(player), spots)) {
            retry.put(player.getUUID(), session.server.getTickCount() + 40);
            GameSession.notify(player, "failed");
        } else {
            retry.remove(player.getUUID());
            session.sync(player);
        }
    }
}
