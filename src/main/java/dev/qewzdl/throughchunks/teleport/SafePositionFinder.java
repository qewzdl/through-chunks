package dev.qewzdl.throughchunks.teleport;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import dev.qewzdl.throughchunks.chunk.ChunkBounds;
import java.util.*;

public final class SafePositionFinder {
    private static final int NETHER_CEILING = 127;
    private static final double HALF_WIDTH = 0.301;
    private static final double HEIGHT = 1.801;
    private static final List<Integer> COLUMNS = java.util.stream.IntStream.range(0, 256).boxed()
            .sorted(Comparator.comparingDouble(i -> Math.hypot(i % 16 - 7.5, i / 16 - 7.5))).toList();

    private SafePositionFinder() {}

    public static List<Vec3> find(ServerLevel level, ChunkBounds chunk, Vec3 target, int count) {
        var candidates = new ArrayList<Vec3>();
        scan(level, chunk, target, count, candidates, 0, 256);
        return candidates;
    }

    private static void scan(ServerLevel level, ChunkBounds chunk, Vec3 target, int count,
                             List<Vec3> candidates, int from, int to) {
        boolean nether = level.dimension() == Level.NETHER;
        var cursor = new BlockPos.MutableBlockPos();
        double best = Double.POSITIVE_INFINITY;
        for (int column = from; column < to; column++) {
            int index = COLUMNS.get(column);
            int x = chunk.minX() + index % 16;
            int z = chunk.minZ() + index / 16;
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (nether) top = Math.min(top, NETHER_CEILING - 2);
            int bottom = level.getMinY() + 1;
            if (!nether && target == null) bottom = top;
            double horizontal = target == null ? 0 : target.distanceToSqr(x + 0.5, target.y, z + 0.5);
            if (candidates.size() >= count && horizontal >= best) continue;
            if (target != null && Double.isFinite(best)) {
                double reach = Math.sqrt(best - horizontal);
                top = Math.min(top, (int) Math.floor(target.y + reach));
                bottom = Math.max(bottom, (int) Math.ceil(target.y - reach));
            }
            for (int y = top; y >= bottom && y > level.getMinY(); y--) {
                if (target != null && candidates.size() >= count && horizontal + Math.pow(y - target.y, 2) >= best) {
                    if (y <= target.y) break;
                    continue;
                }
                cursor.set(x, y, z);
                var state = level.getBlockState(cursor);
                if (!state.getCollisionShape(level, cursor).isEmpty() || level.getBlockState(cursor.below()).isAir()) continue;
                if (!safe(level, chunk, cursor)) continue;
                Vec3 point = Vec3.atBottomCenterOf(cursor);
                candidates.add(point);
                if (target == null) {
                    if (candidates.size() == count) return;
                    break;
                }
                candidates.sort(Comparator.comparingDouble(target::distanceToSqr));
                if (candidates.size() > count) candidates.removeLast();
                if (candidates.size() == count) best = candidates.getLast().distanceToSqr(target);
            }
        }
    }

    // Bound the work per server tick even in a solid Nether chunk with no safe surface.
    static void batch(ServerLevel level, ChunkBounds chunk, int count, List<Vec3> spots, int start) {
        scan(level, chunk, null, count, spots, start, start + 16);
    }

    public static boolean safe(ServerLevel level, ChunkBounds chunk, BlockPos feet) {
        if (!chunk.contains(feet) || feet.getY() <= level.getMinY() || feet.getY() + 1 > level.getMaxY()
                || level.dimension() == Level.NETHER && feet.getY() >= NETHER_CEILING - 1) return false;
        Vec3 center = Vec3.atBottomCenterOf(feet);
        var box = new AABB(center.x - HALF_WIDTH, center.y, center.z - HALF_WIDTH,
                center.x + HALF_WIDTH, center.y + HEIGHT, center.z + HALF_WIDTH);
        if (!level.getWorldBorder().isWithinBounds(box)) return false;
        BlockPos below = feet.below();
        var floor = level.getBlockState(below);
        if (!floor.isFaceSturdy(level, below, Direction.UP) || danger(floor)
                || danger(level.getBlockState(feet)) || danger(level.getBlockState(feet.above()))) return false;
        if (!level.noCollision(box)) return false;
        // Nether portal blocks have no damaging collision. Every arrival resets vanilla portal cooldown.
        if (level.dimension() == Level.NETHER) {
            for (var direction : Direction.Plane.HORIZONTAL) {
                BlockPos side = feet.relative(direction);
                // The wall prevents stepping into the neighboring chunk, even at a portal on its edge.
                if (!chunk.contains(side)) continue;
                if (danger(level.getBlockState(side))) return false;
                for (int depth = 1; depth <= 4; depth++) {
                    var neighbor = level.getBlockState(side.below(depth));
                    if (danger(neighbor)) return false;
                    if (neighbor.isFaceSturdy(level, side.below(depth), Direction.UP)) break;
                }
            }
        }
        return true;
    }

    private static boolean danger(BlockState state) {
        return !state.getFluidState().isEmpty() || state.is(BlockTags.FIRE) || state.is(BlockTags.CAMPFIRES)
                || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.CACTUS) || state.is(Blocks.POWDER_SNOW)
                || state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.WITHER_ROSE)
                || state.is(Blocks.POINTED_DRIPSTONE) || state.is(Blocks.END_GATEWAY)
                || state.is(Blocks.END_PORTAL);
    }
}
