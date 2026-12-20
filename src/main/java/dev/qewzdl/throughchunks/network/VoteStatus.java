package dev.qewzdl.throughchunks.network;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.network.RegistryFriendlyByteBuf;

public record VoteStatus(long revision, long id, String initiator, int votes,
                        int eligible, int required, long remainingNanos, boolean voted)
        implements CustomPacketPayload {
    public static final Type<VoteStatus> TYPE = new Type<>(Identifier.fromNamespaceAndPath("throughchunks", "vote_v2"));
    public static final StreamCodec<RegistryFriendlyByteBuf, VoteStatus> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, VoteStatus::revision,
            ByteBufCodecs.VAR_LONG, VoteStatus::id,
            ByteBufCodecs.STRING_UTF8, VoteStatus::initiator,
            ByteBufCodecs.VAR_INT, VoteStatus::votes,
            ByteBufCodecs.VAR_INT, VoteStatus::eligible,
            ByteBufCodecs.VAR_INT, VoteStatus::required,
            ByteBufCodecs.VAR_LONG, VoteStatus::remainingNanos,
            ByteBufCodecs.BOOL, VoteStatus::voted, VoteStatus::new);

    public int percent() { return eligible == 0 ? 0 : (int) Math.round(100.0 * votes / eligible); }

    @Override
    public Type<VoteStatus> type() { return TYPE; }
}
