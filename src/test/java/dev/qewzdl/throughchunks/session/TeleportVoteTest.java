package dev.qewzdl.throughchunks.session;

import dev.qewzdl.throughchunks.session.TeleportVote.Result;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.junit.jupiter.api.Assertions.*;

class TeleportVoteTest {
    private final TeleportVote vote = new TeleportVote();
    private final UUID a = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();
    private final UUID c = UUID.randomUUID();
    private final UUID d = UUID.randomUUID();

    @ParameterizedTest
    @CsvSource({"1,1", "2,2", "3,2", "4,3", "5,3", "6,4", "7,4", "8,5", "9,5", "10,6"})
    void onlyStrictMajorityPasses(int size, int threshold) {
        var players = new LinkedHashSet<UUID>();
        while (players.size() < size) players.add(UUID.randomUUID());
        vote.reconcile(players, 0);
        var iterator = players.iterator();
        for (int i = 1; i < threshold; i++) {
            assertEquals(Result.UPDATED, vote.press(iterator.next(), "A", 0, 30));
            assertEquals(i, vote.count());
        }
        assertEquals(Result.PASSED, vote.press(iterator.next(), "B", 0, 30));
        assertFalse(vote.active());
    }

    @Test
    void debounceWithdrawalAndExpiry() {
        vote.reconcile(Set.of(a, b), 0);
        assertEquals(Result.UPDATED, vote.press(a, "A", 0, 1));
        assertEquals(Result.IGNORED, vote.press(a, "A", 10_000_000, 1));
        assertEquals(1, vote.count());
        assertEquals(Result.CANCELLED, vote.press(a, "A", 500_000_000, 1));
        assertFalse(vote.active());
        vote.press(a, "A", 1_000_000_000L, 1);
        assertTrue(vote.reconcile(Set.of(a, b), 2_000_000_000L));
        assertFalse(vote.active());
        assertEquals(Result.UPDATED, vote.press(b, "B", 2_000_000_000L, 1));
        assertEquals("B", vote.initiator());
    }

    @Test
    void joiningLeavingAndExclusionNeverAutoPass() {
        vote.reconcile(Set.of(a, b, c), 0);
        vote.press(a, "A", 0, 30);
        assertEquals(Result.IGNORED, vote.press(d, "D", 0, 30));
        vote.reconcile(Set.of(a, b, c, d), 1);
        assertEquals(Result.UPDATED, vote.press(b, "B", 2, 30));
        vote.reconcile(Set.of(a, b, c), 3);
        assertTrue(vote.active());
        assertEquals(2, vote.count());
        vote.reconcile(Set.of(a, c), 4);
        assertFalse(vote.voted(b));
        vote.reconcile(Set.of(a), 5);
        assertTrue(vote.active());
        assertEquals(Result.PASSED, vote.press(a, "A", 500_000_000, 30));
        assertEquals(Result.IGNORED, vote.press(a, "A", 500_000_001, 30));
    }

    @Test
    void cancellationDropsAllVotes() {
        vote.reconcile(Set.of(a, b), 0);
        vote.press(a, "A", 0, 30);
        assertTrue(vote.cancel());
        assertFalse(vote.cancel());
        assertEquals(Result.UPDATED, vote.press(b, "B", 1, 30));
        assertFalse(vote.voted(a));
        vote.reconcile(Set.of(a), 2);
        assertFalse(vote.active());
    }
}
