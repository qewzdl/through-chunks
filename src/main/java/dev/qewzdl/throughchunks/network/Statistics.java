package dev.qewzdl.throughchunks.network;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.network.RegistryFriendlyByteBuf;

public record Statistics(long revision, long nanos, long random, long total,
                        boolean running)
        implements CustomPacketPayload {
    public static final Type<Statistics> TYPE = new Type<>(Identifier.fromNamespaceAndPath("throughchunks", "stats_v2"));
    public static final StreamCodec<RegistryFriendlyByteBuf, Statistics> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, Statistics::revision,
            ByteBufCodecs.VAR_LONG, Statistics::nanos,
            ByteBufCodecs.VAR_LONG, Statistics::random,
            ByteBufCodecs.VAR_LONG, Statistics::total,
            ByteBufCodecs.BOOL, Statistics::running, Statistics::new);

    @Override
    public Type<Statistics> type() { return TYPE; }
}
