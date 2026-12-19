package dev.qewzdl.throughchunks.network;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.network.RegistryFriendlyByteBuf;

public record RandomRequest() implements CustomPacketPayload {
    public static final RandomRequest INSTANCE = new RandomRequest();
    public static final Type<RandomRequest> TYPE = new Type<>(Identifier.fromNamespaceAndPath("throughchunks", "random"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RandomRequest> CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<RandomRequest> type() { return TYPE; }
}
