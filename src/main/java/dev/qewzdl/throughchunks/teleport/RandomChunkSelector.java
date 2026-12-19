package dev.qewzdl.throughchunks.teleport;

import dev.qewzdl.throughchunks.chunk.ChunkBounds;
import java.util.random.RandomGenerator;

public final class RandomChunkSelector {
    private RandomChunkSelector() {}

    public static ChunkBounds next(ChunkBounds origin, int min, int max, RandomGenerator rng) {
        // Use Euclidean distance and cap retries for narrow or zero-width rings.
        long near = (long) min * min;
        long far = (long) max * max;
        for (int i = 0; i < 64; i++) {
            int dx = rng.nextInt(-max, max + 1);
            int dz = rng.nextInt(-max, max + 1);
            long distance = (long) dx * dx + (long) dz * dz;
            if (distance >= near && distance <= far) return new ChunkBounds(origin.x() + dx, origin.z() + dz);
        }
        // Thin rings can contain only the four axial points.
        int offset = rng.nextBoolean() ? min : -min;
        return rng.nextBoolean() ? new ChunkBounds(origin.x() + offset, origin.z())
                : new ChunkBounds(origin.x(), origin.z() + offset);
    }
}
