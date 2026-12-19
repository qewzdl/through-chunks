package dev.qewzdl.throughchunks.config;

public record ServerConfig(int minimumTeleportDistanceChunks, int maximumTeleportDistanceChunks,
                           int teleportCooldownSeconds, int maximumSearchAttempts,
                           boolean allowRandomTeleport, boolean allowEnderPearlTeleport,
                           boolean restrictBlockInteractions, boolean restrictEntityInteractions,
                           boolean restrictCreativePlayers) {
    public static final ServerConfig DEFAULT = new ServerConfig(8, 512, 10, 32, true, true, true, true, true);

    public ServerConfig {
        if (minimumTeleportDistanceChunks < 1 || maximumTeleportDistanceChunks < minimumTeleportDistanceChunks
                || maximumTeleportDistanceChunks > 1_875_000 || teleportCooldownSeconds < 0
                || teleportCooldownSeconds > 86400 || maximumSearchAttempts < 1 || maximumSearchAttempts > 1024) {
            throw new IllegalArgumentException("Invalid teleport limits");
        }
    }
}
