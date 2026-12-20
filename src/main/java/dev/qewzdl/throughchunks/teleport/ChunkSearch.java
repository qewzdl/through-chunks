package dev.qewzdl.throughchunks.teleport;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import dev.qewzdl.throughchunks.chunk.ChunkBounds;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

public final class ChunkSearch implements AutoCloseable {
    public static final TicketType SEARCH = new TicketType(TicketType.NO_TIMEOUT,
            TicketType.FLAG_LOADING | TicketType.FLAG_KEEP_DIMENSION_ACTIVE);
    private static final int LOAD_TIMEOUT = 600;

    public final ServerLevel level;
    public final TeleportCause cause;
    public final long revision;
    private final Supplier<ChunkBounds> selector;
    private final List<ChunkPos> tickets = new ArrayList<>();
    private final List<Vec3> spots = new ArrayList<>();
    private int attempts;
    private int column;
    private int age;
    private ChunkBounds chunk;
    private CompletableFuture<?> loading;
    private Supplier<ChunkBounds> neighbors;
    private final int neighborCount;
    private int remainingNeighbors;
    private boolean prepared;

    public ChunkSearch(ServerLevel level, TeleportCause cause, long revision, Supplier<ChunkBounds> selector,
                       int attempts, int radius) {
        this.level = level;
        this.cause = cause;
        this.revision = revision;
        this.selector = selector;
        this.attempts = attempts;
        neighborCount = (radius * 2 + 1) * (radius * 2 + 1) - 1;
    }

    public boolean exhausted() { return chunk == null && attempts == 0; }
    public int ticketCount() { return tickets.size(); }
    public boolean prepared() { return prepared; }
    public ChunkBounds chunk() { return chunk; }

    private boolean load(ChunkBounds chunk) {
        var pos = new ChunkPos(chunk.x(), chunk.z());
        if (!chunk.valid() || !level.getWorldBorder().isWithinBounds(pos)) return false;
        tickets.add(pos);
        loading = level.getChunkSource().addTicketAndLoadWithRadius(SEARCH, pos, 0);
        age = 0;
        return true;
    }

    // All world access stays on the server thread. Only one FULL request may be outstanding.
    public boolean poll(int players, boolean background, boolean throttled) {
        if (chunk != null && !level.getWorldBorder().isWithinBounds(tickets.getFirst())) {
            close();
            return false;
        }
        if (!background && prepared) return true;
        if (loading != null) {
            if (!loading.isDone()) {
                if (++age > LOAD_TIMEOUT) close();
                return false;
            }
            var pos = tickets.getLast();
            if (loading.isCompletedExceptionally() || level.getChunkSource().getChunkNow(pos.x(), pos.z()) == null) {
                close();
                return false;
            }
            loading = null;
        }
        if (throttled || exhausted()) return false;
        if (chunk == null) {
            attempts--;
            var next = selector.get();
            if (load(next)) chunk = next;
            return false;
        }
        if (!prepared) {
            SafePositionFinder.batch(level, chunk, players, spots, column);
            column += 16;
            if (spots.size() < players && column < 256) return false;
            if (!canLand(players)) {
                close();
                return false;
            }
            prepared = true;
            neighbors = nearest(chunk);
            remainingNeighbors = neighborCount;
        }
        if (background && remainingNeighbors > 0) {
            remainingNeighbors--;
            load(neighbors.get());
            return false;
        }
        return true;
    }

    public boolean canLand(int players) {
        if (spots.isEmpty() || !level.getWorldBorder().isWithinBounds(tickets.getFirst())) return false;
        int limit = level.getGameRules().get(GameRules.MAX_ENTITY_CRAMMING);
        if (limit > 0 && (long) spots.size() * limit < players) return false;
        for (var point : spots) {
            if (!SafePositionFinder.safe(level, chunk, BlockPos.containing(point))) return false;
        }
        return true;
    }

    public boolean land(List<ServerPlayer> team) {
        return canLand(team.size()) && GroupTransfer.apply(level, chunk, team, spots);
    }

    @Override
    public void close() {
        for (var pos : tickets) level.getChunkSource().removeTicketWithRadius(SEARCH, pos, 0);
        tickets.clear();
        spots.clear();
        chunk = null;
        loading = null;
        prepared = false;
        column = 0;
    }

    public static Supplier<ChunkBounds> nearest(ChunkBounds center) {
        // Traverse successively larger rings without building an unbounded candidate list.
        return new Supplier<>() {
            int x, z, dx, dz = -1;

            @Override
            public ChunkBounds get() {
                if (x == z || x < 0 && x == -z || x > 0 && x == 1 - z) {
                    int old = dx;
                    dx = -dz;
                    dz = old;
                }
                x += dx;
                z += dz;
                return new ChunkBounds(center.x() + x, center.z() + z);
            }
        };
    }
}
