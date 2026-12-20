package dev.qewzdl.throughchunks.teleport;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.Pose;
import dev.qewzdl.throughchunks.chunk.ChunkBounds;
import org.slf4j.LoggerFactory;
import net.minecraft.world.level.portal.TeleportTransition;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class GroupTransfer {
    private record Origin(ServerLevel level, Vec3 position) {}
    private GroupTransfer() {}

    public static <P, V> Map<P, V> plan(List<P> team, List<V> spots, int cramming) {
        if (team.isEmpty() || spots.isEmpty() || cramming > 0 && (long) spots.size() * cramming < team.size()) {
            return Map.of();
        }
        var result = new LinkedHashMap<P, V>();
        for (int i = 0; i < team.size(); i++) result.put(team.get(i), spots.get(i % spots.size()));
        return result;
    }

    public static boolean apply(ServerLevel level, ChunkBounds chunk, List<ServerPlayer> team, List<Vec3> spots) {
        return apply(level, chunk, team, spots, null);
    }

    public static boolean apply(ServerLevel level, ChunkBounds chunk, List<ServerPlayer> team, List<Vec3> spots, TeleportTransition portal) {
        var assignments = plan(team, spots, level.getGameRules().get(GameRules.MAX_ENTITY_CRAMMING));
        if (assignments.isEmpty()) return false;
        for (var entry : assignments.entrySet()) {
            var player = entry.getKey();
            var point = entry.getValue();
            var box = player.getDimensions(Pose.STANDING).makeBoundingBox(point);
            if (!chunk.contains(box) || !player.isAlive() || !player.connection.isAcceptingMessages()
                    || !level.getWorldBorder().isWithinBounds(box)
                    || box.maxY > level.getMaxY() + 1 || !level.noCollision(player, box, true)) return false;
        }
        var origins = new LinkedHashMap<ServerPlayer, Origin>();
        try {
            for (var entry : assignments.entrySet()) {
                var player = entry.getKey();
                origins.put(player, new Origin(player.level(), player.position()));
                if (portal != null && player == team.getFirst()) {
                    player.stopRiding();
                    if (player.teleport(portal.withPosition(entry.getValue())) == null) {
                        throw new IllegalStateException("Portal rejected");
                    }
                    reset(player);
                } else {
                    move(player, level, entry.getValue());
                }
            }
            return true;
        } catch (RuntimeException failure) {
            origins.forEach((player, origin) -> {
                try {
                    move(player, origin.level, origin.position);
                } catch (RuntimeException rollback) {
                    failure.addSuppressed(rollback);
                }
            });
            LoggerFactory.getLogger("throughchunks").error("Group transfer failed", failure);
            return false;
        }
    }

    private static void move(ServerPlayer player, ServerLevel level, Vec3 point) {
        if (player.isSleeping()) player.stopSleepInBed(true, true);
        player.stopRiding();
        if (!player.teleportTo(level, point.x, point.y, point.z, Set.of(), player.getYRot(), player.getXRot(), true)) {
            throw new IllegalStateException("Teleport rejected for " + player.getUUID());
        }
        reset(player);
    }

    private static void reset(ServerPlayer player) {
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        player.resetCurrentImpulseContext();
        player.setPortalCooldown();
    }
}
