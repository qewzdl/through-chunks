package dev.qewzdl.throughchunks.network;

import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PayloadTest {
    @Test
    void everyPayloadConsumesOnlyItsOwnBytes() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        roundTrip(TeamStatus.CODEC, new TeamStatus(83, "minecraft:the_nether", -999, 456, 789, true, 15));
        roundTrip(RandomRequest.CODEC, new RandomRequest(83));
        var vote = new VoteStatus(83, 1, "Alex", 2, 3, 2, 20000000000L, true);
        roundTrip(VoteStatus.CODEC, vote);
        assertEquals(67, vote.percent());
        roundTrip(Statistics.CODEC, new Statistics(83, 555555555555L, 123, 9999999999L, true));
        roundTrip(Transition.CODEC, new Transition(5, 83, Transition.ARRIVE));
    }

    private static <T> void roundTrip(StreamCodec<RegistryFriendlyByteBuf, T> codec, T value) {
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            codec.encode(buffer, value);
            buffer.writeByte(91);
            assertEquals(value, codec.decode(buffer));
            assertEquals(91, buffer.readByte());
        } finally {
            buffer.release();
        }
    }
}
