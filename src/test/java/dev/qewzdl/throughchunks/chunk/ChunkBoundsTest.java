package dev.qewzdl.throughchunks.chunk;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

class ChunkBoundsTest {
    @ParameterizedTest
    @CsvSource({"0,0", "15,0", "16,1", "127,7", "-1,-1", "-16,-1", "-17,-2", "-32,-2"})
    void floorDivision(int coordinate, int chunk) {
        var point = new BlockPos(coordinate, -50, coordinate);
        var bounds = new ChunkBounds(chunk, chunk);
        assertEquals(bounds, ChunkBounds.at(point));
        assertTrue(bounds.contains(point));
        assertFalse(bounds.contains(point.offset(16, 0, 0)));
        assertFalse(bounds.contains(point.offset(0, 0, -16)));
    }

    @Test
    void boxMayTouchButNeverCross() {
        var bounds = new ChunkBounds(-1, 1);
        var box = new AABB(-16, -500, 16, 0, 600, 32);
        assertTrue(bounds.contains(box));
        assertFalse(bounds.contains(box.move(0, 0, -0.00001)));
        assertFalse(bounds.contains(box.move(0.00001, 0, 0)));
    }

    @Test
    void wallKeepsVerticalMotionAndSlides() {
        var bounds = new ChunkBounds(0, 0);
        var box = new AABB(1, 5, 3, 2, 7, 4);
        assertEquals(new Vec3(-1, 120, 12), bounds.clip(box, new Vec3(-100, 120, 50)));
        assertEquals(new Vec3(14, -5, 1), bounds.clip(box, new Vec3(20, -5, 1)));
    }
}
