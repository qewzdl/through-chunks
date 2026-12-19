package dev.qewzdl.throughchunks.network;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.network.RegistryFriendlyByteBuf;
import dev.qewzdl.throughchunks.chunk.ChunkBounds;

public record TeamStatus(String dimension, int x, int z, int remainingMillis, boolean searching, int rules)
        implements CustomPacketPayload {
    public static final int PARTICIPANT = 1;
    public static final int BLOCKS = 2;
    public static final int ENTITIES = 4;
    public static final int RANDOM = 8;
    public static final Type<TeamStatus> TYPE = new Type<>(Identifier.fromNamespaceAndPath("throughchunks", "status"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TeamStatus> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, TeamStatus::dimension, ByteBufCodecs.INT, TeamStatus::x,
            ByteBufCodecs.INT, TeamStatus::z, ByteBufCodecs.VAR_INT, TeamStatus::remainingMillis,
            ByteBufCodecs.BOOL, TeamStatus::searching, ByteBufCodecs.VAR_INT, TeamStatus::rules, TeamStatus::new);

    public boolean has(int flag) { return (rules & flag) != 0; }
    public ChunkBounds bounds() { return new ChunkBounds(x, z); }

    @Override
    public Type<TeamStatus> type() { return TYPE; }
}
