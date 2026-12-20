package dev.qewzdl.throughchunks.session;

import com.mojang.serialization.JsonOps;
import dev.qewzdl.throughchunks.teleport.TeleportCause;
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

    @Test
    void migratesVersionOneWithoutLosingDeadline() {
        var legacy = com.google.gson.JsonParser.parseString("""
                {"version":1,"active":{"dimension":"minecraft:the_nether","x":-23,"z":79},"readyAt":9981}
                """);
        var migrated = WorldState.CODEC.parse(JsonOps.INSTANCE, legacy).getOrThrow();
        assertEquals(new WorldState.Active(Level.NETHER, new ChunkBounds(-23, 79)), migrated.active());
        assertEquals(9981, migrated.readyAt());
        assertEquals(0, migrated.timer.nanos());
        assertEquals(0, migrated.total);
        assertEquals(0, migrated.random);
        var updated = WorldState.CODEC.encodeStart(JsonOps.INSTANCE, migrated).getOrThrow().getAsJsonObject();
        assertEquals(2, updated.get("version").getAsInt());
    }

    @Test
    void countsCommittedChangesOnlyAndRestoresPortalChunk() {
        var data = new WorldState(null, 0);
        var first = new WorldState.Active(Level.OVERWORLD, new ChunkBounds(0, 0));
        var random = new WorldState.Active(Level.OVERWORLD, new ChunkBounds(-10, 97));
        var portal = new WorldState.Active(Level.NETHER, new ChunkBounds(-1, 0));
        data.commit(first, 0, TeleportCause.INITIAL_SPAWN);
        assertEquals(0, data.total);
        data.commit(random, 3500, TeleportCause.RANDOM);
        data.commit(random, 3500, TeleportCause.RANDOM);
        assertEquals(1, data.total);
        data.commit(first, 3500, TeleportCause.ENDER_PEARL);
        data.commit(portal, 3500, TeleportCause.NETHER_PORTAL);
        data.commit(portal, 3500, TeleportCause.ADMIN);
        data.timer.sample(100, true);
        data.timer.sample(1234567891011L, false);
        var encoded = WorldState.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow();
        var copy = WorldState.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
        assertEquals(portal, copy.active());
        assertEquals(1, copy.random);
        assertEquals(3, copy.total);
        assertEquals(1234567890911L, copy.timer.nanos());
        assertEquals(3500, copy.readyAt());
    }

    @Test
    void previousV2SaveUsesOnlyThePrimaryChunk() {
        var saved = com.google.gson.JsonParser.parseString("""
                {"version":2,"active":{"dimension":"minecraft:the_nether","x":-2,"z":2,"east":1},
                 "readyAt":31000,"playedNanos":999,"randomTeleports":5,"totalTeleports":7}
                """);
        var state = WorldState.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();
        assertEquals(new WorldState.Active(Level.NETHER, new ChunkBounds(-2, 2)), state.active());
        assertFalse(state.active().bounds().contains(new net.minecraft.core.BlockPos(-16, 125, 32)));
        assertEquals(31000, state.readyAt());
        assertEquals(999, state.timer.nanos());
        assertEquals(5, state.random);
        assertEquals(7, state.total);
        var updated = WorldState.CODEC.encodeStart(JsonOps.INSTANCE, state).getOrThrow().getAsJsonObject();
        assertFalse(updated.getAsJsonObject("active").has("east"));
    }
}
