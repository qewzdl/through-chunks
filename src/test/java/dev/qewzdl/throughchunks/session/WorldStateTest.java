package dev.qewzdl.throughchunks.session;

import com.mojang.serialization.JsonOps;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;
import dev.qewzdl.throughchunks.chunk.ChunkBounds;

import static org.junit.jupiter.api.Assertions.*;

class WorldStateTest {
    @org.junit.jupiter.api.BeforeAll
    static void initializeRegistries() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test
    void saveAndRestoreTeam() {
        var active = new WorldState.Active(Level.NETHER, new ChunkBounds(-12, 74));
        var data = new WorldState(active, 45899);
        var encoded = WorldState.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow();
        var copy = WorldState.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
        assertEquals(active, copy.active());
        assertEquals(45899, copy.readyAt());
        encoded.getAsJsonObject().addProperty("version", 3);
        assertTrue(WorldState.CODEC.parse(JsonOps.INSTANCE, encoded).isError());
    }

    @Test
    void oneTeamDeadlineExceptPearls() {
        var gate = new TransferGate();
        assertFalse(gate.begin(100, true, 200));
        assertTrue(gate.begin(100, false, 200));
        gate.finish(100, false);
        assertTrue(gate.begin(200, true, 200));
    }

    @Test
    void conflictingRequestsAndRetryDelay() {
        var gate = new TransferGate();
        assertTrue(gate.begin(0, true, 0));
        assertFalse(gate.begin(10000, false, 0));
        assertFalse(gate.begin(10000, true, 0));
        gate.finish(10001, true);
        assertFalse(gate.begin(10002, true, 0));
        assertTrue(gate.begin(11001, true, 0));
    }
}
