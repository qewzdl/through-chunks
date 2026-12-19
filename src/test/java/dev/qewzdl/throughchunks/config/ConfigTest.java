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
}
