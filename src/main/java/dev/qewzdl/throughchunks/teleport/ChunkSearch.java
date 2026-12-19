package dev.qewzdl.throughchunks.teleport;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import dev.qewzdl.throughchunks.chunk.ChunkBounds;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

public final class ChunkSearch implements AutoCloseable {
    public static final TicketType SEARCH = new TicketType(TicketType.NO_TIMEOUT,
            TicketType.FLAG_LOADING | TicketType.FLAG_KEEP_DIMENSION_ACTIVE);
    private static final int LOAD_TIMEOUT = 600;

    public enum Cause { START, RANDOM, SET }
    public final ServerLevel level;
    public final Cause cause;
    private final Supplier<ChunkBounds> selector;
    private int attempts;
    private int age;
    private ChunkPos ticket;
    private CompletableFuture<?> loading;

    public ChunkSearch(ServerLevel level, Cause cause, Supplier<ChunkBounds> selector, int attempts) {
        this.level = level;
        this.cause = cause;
        this.selector = selector;
        this.attempts = attempts;
    }

    public boolean exhausted() { return ticket == null && attempts == 0; }

    // Keep the ticket until the server thread has validated and used the result.
    public ChunkBounds poll() {
        if (ticket == null) {
            attempts--;
            var candidate = selector.get();
            var pos = new ChunkPos(candidate.x(), candidate.z());
            if (!candidate.valid() || !level.getWorldBorder().isWithinBounds(pos)) return null;
            ticket = pos;
            loading = level.getChunkSource().addTicketAndLoadWithRadius(SEARCH, ticket, 0);
            age = 0;
        }
        if (!loading.isDone()) {
            if (++age > LOAD_TIMEOUT) close();
            return null;
        }
        loading.join();
        if (level.getChunkSource().getChunkNow(ticket.x(), ticket.z()) == null) {
            close();
            return null;
        }
        return new ChunkBounds(ticket.x(), ticket.z());
    }

    @Override
    public void close() {
        if (ticket != null) {
            level.getChunkSource().removeTicketWithRadius(SEARCH, ticket, 0);
            ticket = null;
            loading = null;
        }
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
