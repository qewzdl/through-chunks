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
import java.util.Optional;

public final class WorldState extends SavedData {
    public record Active(ResourceKey<Level> dimension, ChunkBounds bounds) {}

    private static final Codec<Active> ACTIVE = RecordCodecBuilder.create(i -> i.group(
            Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(Active::dimension),
            Codec.intRange(-ChunkBounds.LIMIT, ChunkBounds.LIMIT - 1).fieldOf("x").forGetter(a -> a.bounds.x()),
            Codec.intRange(-ChunkBounds.LIMIT, ChunkBounds.LIMIT - 1).fieldOf("z").forGetter(a -> a.bounds.z())
    ).apply(i, (dimension, x, z) -> new Active(dimension, new ChunkBounds(x, z))));

    public static final Codec<WorldState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(1, 1).fieldOf("version").forGetter(s -> 1),
            ACTIVE.optionalFieldOf("active").forGetter(s -> Optional.ofNullable(s.active)),
            Codec.LONG.optionalFieldOf("readyAt", 0L).forGetter(s -> s.readyAt)
    ).apply(i, (version, active, readyAt) -> new WorldState(active.orElse(null), readyAt)));

    private static final SavedDataType<WorldState> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath("throughchunks", "team"), () -> new WorldState(null, 0),
            CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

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

    void update(Active next, long deadline) {
        active = next;
        readyAt = deadline;
        setDirty();
    }
}
