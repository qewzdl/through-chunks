package dev.qewzdl.throughchunks.session;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.server.MinecraftServer;
import dev.qewzdl.throughchunks.chunk.ChunkBounds;
import dev.qewzdl.throughchunks.teleport.TeleportCause;
import java.util.Optional;

public final class WorldState extends SavedData {
    public record Active(ResourceKey<Level> dimension, ChunkBounds bounds) {}

    private static final Codec<Active> ACTIVE = RecordCodecBuilder.create(i -> i.group(
            Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(Active::dimension),
            Codec.intRange(-ChunkBounds.LIMIT, ChunkBounds.LIMIT - 1).fieldOf("x").forGetter(a -> a.bounds.x()),
            Codec.intRange(-ChunkBounds.LIMIT, ChunkBounds.LIMIT - 1).fieldOf("z").forGetter(a -> a.bounds.z())
    ).apply(i, (dimension, x, z) -> new Active(dimension, new ChunkBounds(x, z))));

    private static final Codec<Long> COUNT = Codec.LONG.validate(value -> value >= 0
            ? com.mojang.serialization.DataResult.success(value)
            : com.mojang.serialization.DataResult.error(() -> "Negative statistic"));
    public static final Codec<WorldState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(1, 2).fieldOf("version").forGetter(s -> 2),
            ACTIVE.optionalFieldOf("active").forGetter(s -> Optional.ofNullable(s.active)),
            Codec.LONG.optionalFieldOf("readyAt", 0L).forGetter(s -> s.readyAt),
            COUNT.optionalFieldOf("playedNanos", 0L).forGetter(s -> s.timer.nanos()),
            COUNT.optionalFieldOf("randomTeleports", 0L).forGetter(s -> s.random),
            COUNT.optionalFieldOf("totalTeleports", 0L).forGetter(s -> s.total)
    ).apply(i, (version, active, readyAt, nanos, random, total) -> {
        var state = new WorldState(active.orElse(null), readyAt);
        state.timer = new GameTimer(nanos);
        state.random = random;
        state.total = total;
        if (version == 1) state.setDirty();
        return state;
    }));

    private static final SavedDataType<WorldState> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath("throughchunks", "team"), () -> new WorldState(null, 0),
            CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    GameTimer timer = new GameTimer(0);
    long random;
    long total;
    private Active active;
    private long readyAt;
    private GameSession session;

    WorldState(Active active, long readyAt) {
        this.active = active;
        this.readyAt = readyAt;
    }

    public static GameSession session(MinecraftServer server) {
        var state = server.getDataStorage().computeIfAbsent(TYPE);
        if (state.session == null) {
            if (state.active != null && server.getLevel(state.active.dimension) == null) state.update(null, 0);
            if (state.readyAt > System.currentTimeMillis() + 86_400_000L) state.update(state.active, 0);
            state.session = new GameSession(server, state);
        }
        return state.session;
    }

    public Active active() { return active; }
    long readyAt() { return readyAt; }

    void commit(Active next, long deadline, TeleportCause cause) {
        if (next.equals(active)) return;
        if (active != null && cause != TeleportCause.INITIAL_SPAWN) {
            total++;
            if (cause == TeleportCause.RANDOM) random++;
        }
        update(next, deadline);
    }

    private void update(Active next, long deadline) {
        active = next;
        readyAt = deadline;
        setDirty();
    }
}
