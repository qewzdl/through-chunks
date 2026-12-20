package dev.qewzdl.throughchunks.network;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.network.RegistryFriendlyByteBuf;

public record RandomRequest(long revision)
        implements CustomPacketPayload {
    public static final Type<RandomRequest> TYPE = new Type<>(Identifier.fromNamespaceAndPath("throughchunks", "random_v2"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RandomRequest> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, RandomRequest::revision, RandomRequest::new);

    @Override
    public Type<RandomRequest> type() { return TYPE; }
}
