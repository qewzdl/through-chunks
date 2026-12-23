package dev.qewzdl.throughchunks.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class ConfigTest {
    @Test
    void mergeWithDefaults() {
        var config = ConfigFile.parse("{\"teleportCooldownSeconds\": 0}", ServerConfig.DEFAULT, ServerConfig.class);
        assertEquals(0, config.teleportCooldownSeconds());
        assertTrue(config.allowEnderPearlTeleport());
        assertEquals(512, config.maximumTeleportDistanceChunks());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{", "{\"maximumSearchAttempts\":0}", "{\"minimumTeleportDistanceChunks\":513}",
            "{\"allowRandomTeleport\":1}", "{\"teleportCooldownSeconds\":-1}"})
    void invalidSettingsAreRejected(String data) {
        assertThrows(RuntimeException.class, () -> ConfigFile.parse(data, ServerConfig.DEFAULT, ServerConfig.class));
    }

    @Test
    void saveResetAndFailedReplacement(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
        var path = dir.resolve("server.json");
        var config = ConfigFile.replace(ServerConfig.DEFAULT, "teleportPreloadRadius", 2, ServerConfig.class);
        ConfigFile.save(path, config);
        assertEquals(config, ConfigFile.parse(java.nio.file.Files.readString(path), ServerConfig.DEFAULT, ServerConfig.class));
        ConfigFile.save(path, ServerConfig.DEFAULT);
        assertEquals(ServerConfig.DEFAULT, ConfigFile.parse(java.nio.file.Files.readString(path), config, ServerConfig.class));
        var original = java.nio.file.Files.readString(path);
        assertThrows(java.io.IOException.class, () -> ConfigFile.save(dir, config));
        assertEquals(original, java.nio.file.Files.readString(path));
        try (var files = java.nio.file.Files.list(dir)) {
            assertEquals(1, files.count());
        }
    }

    @Test
    void oldClientConfigKeepsUserColorAndAddsHudDefaults() {
        var config = ConfigFile.parse("""
                {"borderColor":"#123456","showHud":false}
                """, ClientConfig.DEFAULT, ClientConfig.class);
        assertEquals("#123456", config.borderColor());
        assertFalse(config.showHud());
        assertTrue(config.showVoting());
        assertTrue(config.showTimer());
        assertTrue(config.showPlayerY());
    }

    @Test
    void playerHeightCanBeHiddenIndependently() {
        var config = ClientConfig.DEFAULT.with("showPlayerY", false);
        var restored = ConfigFile.parse(ConfigFile.properties(config).toString(), ClientConfig.DEFAULT, ClientConfig.class);
        assertFalse(restored.showPlayerY());
        assertTrue(restored.showCoordinates());
        assertTrue(ClientConfig.DEFAULT.with("showCoordinates", false).showPlayerY());
    }

    @Test
    void rejectsUnsupportedPreloadAndVoteLimits() {
        for (String key : java.util.List.of("teleportPreloadRadius", "teleportVoteDurationSeconds",
                "teleportPreloadDelaySeconds")) {
            assertThrows(RuntimeException.class, () -> ConfigFile.replace(ServerConfig.DEFAULT, key, -1, ServerConfig.class));
        }
        assertThrows(RuntimeException.class, () -> ConfigFile.replace(ServerConfig.DEFAULT, "teleportPreloadRadius", 3, ServerConfig.class));
        assertThrows(RuntimeException.class, () -> ConfigFile.replace(ServerConfig.DEFAULT, "teleportVoteDurationSeconds", 0, ServerConfig.class));
    }
}
