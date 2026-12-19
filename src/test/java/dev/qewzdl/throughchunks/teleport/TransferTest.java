package dev.qewzdl.throughchunks.teleport;

import dev.qewzdl.throughchunks.chunk.ChunkBounds;
import org.junit.jupiter.api.Test;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class TransferTest {
    @org.junit.jupiter.api.BeforeAll
    static void initializeRegistries() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test
    void randomStaysInClosedAnnulus() {
        var source = new ChunkBounds(-200, 13);
        var random = new Random(89);
        var seen = new HashSet<ChunkBounds>();
        for (int i = 0; i < 10000; i++) {
            var result = RandomChunkSelector.next(source, 8, 512, random);
            double distance = Math.hypot(result.x() - source.x(), result.z() - source.z());
            assertTrue(distance >= 8 && distance <= 512);
            assertNotEquals(source, result);
            seen.add(result);
        }
        assertTrue(seen.size() > 9000);
    }

    @Test
    void exactRadiusTerminates() {
        var origin = new ChunkBounds(0, 0);
        var point = RandomChunkSelector.next(origin, 100003, 100003, new Random(3));
        assertEquals(100003, Math.hypot(point.x(), point.z()));
    }

    @Test
    void startingSearchCoversEachNeighborOnce() {
        var next = ChunkSearch.nearest(new ChunkBounds(-1, 2));
        var seen = new HashSet<ChunkBounds>();
        for (int i = 0; i < 8; i++) {
            var pos = next.get();
            assertEquals(1, Math.max(Math.abs(pos.x() + 1), Math.abs(pos.z() - 2)));
            assertTrue(seen.add(pos));
        }
    }

    @Test
    void noLandingMeansNoAssignments() {
        assertTrue(GroupTransfer.plan(List.of(1, 2), List.of(), 24).isEmpty());
    }

    @Test
    void rejectWholeTeamIfCramming() {
        assertTrue(GroupTransfer.plan(List.of("A", "B", "C"), List.of(2), 2).isEmpty());
    }

    @Test
    void allocateDistinctSpotsBeforeSharing() {
        var team = List.of("B", "A", "C");
        var plan = GroupTransfer.plan(team, List.of(5, 8), 2);
        assertEquals(team, List.copyOf(plan.keySet()));
        assertEquals(List.of(5, 8, 5), List.copyOf(plan.values()));
    }
}
