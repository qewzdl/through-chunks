package dev.qewzdl.throughchunks.network;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.network.RegistryFriendlyByteBuf;

public record Transition(long operation, long revision, byte stage)
        implements CustomPacketPayload {
    public static final Type<Transition> TYPE = new Type<>(Identifier.fromNamespaceAndPath("throughchunks", "transition_v2"));
    public static final StreamCodec<RegistryFriendlyByteBuf, Transition> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, Transition::operation,
            ByteBufCodecs.VAR_LONG, Transition::revision,
            ByteBufCodecs.BYTE, Transition::stage, Transition::new);

    public static final byte DEPART = 0;
    public static final byte ARRIVE = 1;
    public static final byte CANCEL = 2;
    public static final byte VANILLA = 3;

    @Override
    public Type<Transition> type() { return TYPE; }
}
