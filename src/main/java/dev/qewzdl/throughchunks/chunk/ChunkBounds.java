package dev.qewzdl.throughchunks.chunk;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public record ChunkBounds(int x, int z) {
    public static final int SIZE = 16;
    public static final int LIMIT = 1_875_000;

    public static ChunkBounds at(BlockPos pos) {
        var chunk = ChunkPos.containing(pos);
        return new ChunkBounds(chunk.x(), chunk.z());
    }

    public boolean valid() {
        return x >= -LIMIT && x < LIMIT && z >= -LIMIT && z < LIMIT;
    }

    public int minX() { return x * SIZE; }
    public int minZ() { return z * SIZE; }
    public int maxX() { return minX() + SIZE; }
    public int maxZ() { return minZ() + SIZE; }

    public boolean contains(BlockPos pos) {
        return pos.getX() >= minX() && pos.getX() < maxX()
                && pos.getZ() >= minZ() && pos.getZ() < maxZ();
    }

    public boolean contains(AABB box) {
        return box.minX >= minX() && box.maxX <= maxX()
                && box.minZ >= minZ() && box.maxZ <= maxZ();
    }

    public Vec3 clip(AABB box, Vec3 movement) {
        if (contains(box.move(movement))) return movement;
        return new Vec3(clipAxis(movement.x, minX() - box.minX, maxX() - box.maxX),
                movement.y, clipAxis(movement.z, minZ() - box.minZ, maxZ() - box.maxZ));
    }

    private static double clipAxis(double delta, double lower, double upper) {
        return delta > 0 ? Math.min(delta, Math.max(0, upper)) : Math.max(delta, Math.min(0, lower));
    }
}
