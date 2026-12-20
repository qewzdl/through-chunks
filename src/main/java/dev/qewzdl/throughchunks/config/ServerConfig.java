package dev.qewzdl.throughchunks.config;

public record ServerConfig(int minimumTeleportDistanceChunks, int maximumTeleportDistanceChunks,
                           int teleportCooldownSeconds, int maximumSearchAttempts,
                           boolean allowRandomTeleport, boolean allowEnderPearlTeleport,
                           boolean restrictBlockInteractions, boolean restrictEntityInteractions,
                           boolean restrictCreativePlayers, boolean enableTeleportVoting,
                           int teleportVoteDurationSeconds, boolean enableTeleportPreloading,
                           int teleportPreloadRadius, int teleportPreloadDelaySeconds) {
    public static final ServerConfig DEFAULT = new ServerConfig(8, 512, 10, 32, true, true, true, true, true, true, 30, true, 1, 10);

    public ServerConfig {
        if (minimumTeleportDistanceChunks < 1 || maximumTeleportDistanceChunks < minimumTeleportDistanceChunks
                || maximumTeleportDistanceChunks > 1_875_000 || teleportCooldownSeconds < 0
                || teleportCooldownSeconds > 86400 || maximumSearchAttempts < 1 || maximumSearchAttempts > 1024
                || teleportVoteDurationSeconds < 1 || teleportVoteDurationSeconds > 3600
                || teleportPreloadRadius < 0 || teleportPreloadRadius > 2
                || teleportPreloadDelaySeconds < 0 || teleportPreloadDelaySeconds > 86400) {
            throw new IllegalArgumentException("Invalid teleport limits");
        }
    }
}
