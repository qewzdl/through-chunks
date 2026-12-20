package dev.qewzdl.throughchunks.network;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.network.RegistryFriendlyByteBuf;
import dev.qewzdl.throughchunks.chunk.ChunkBounds;

public record TeamStatus(long revision, String dimension, int x, int z,
                        int remainingMillis, boolean searching, int rules)
        implements CustomPacketPayload {
    public static final Type<TeamStatus> TYPE = new Type<>(Identifier.fromNamespaceAndPath("throughchunks", "status_v2"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TeamStatus> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, TeamStatus::revision,
            ByteBufCodecs.STRING_UTF8, TeamStatus::dimension,
            ByteBufCodecs.VAR_INT, TeamStatus::x,
            ByteBufCodecs.VAR_INT, TeamStatus::z,
            // Keep the reserved slot for clients using the original v2 wire layout.
            ByteBufCodecs.VAR_INT, status -> 0,
            ByteBufCodecs.VAR_INT, TeamStatus::remainingMillis,
            ByteBufCodecs.BOOL, TeamStatus::searching,
            ByteBufCodecs.VAR_INT, TeamStatus::rules,
            (revision, dimension, x, z, reserved, remaining, searching, rules) ->
                    new TeamStatus(revision, dimension, x, z, remaining, searching, rules));

    public static final int PARTICIPANT = 1;
    public static final int BLOCKS = 2;
    public static final int ENTITIES = 4;
    public static final int RANDOM = 8;

    public boolean has(int flag) { return (rules & flag) != 0; }

    public ChunkBounds bounds() { return new ChunkBounds(x, z); }

    @Override
    public Type<TeamStatus> type() { return TYPE; }
}
