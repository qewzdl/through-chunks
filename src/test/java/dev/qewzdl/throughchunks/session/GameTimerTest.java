package dev.qewzdl.throughchunks.session;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GameTimerTest {
    @Test
    void excludesPauseEmptyWorldAndOfflineIntervals() {
        var timer = new GameTimer(0);
        timer.sample(500, false);
        timer.sample(900, true);
        timer.sample(1000, false);
        timer.sample(5000, false);
        timer.sample(6000, true);
        timer.sample(6200, true);
        assertEquals(300, timer.nanos());
        var restored = new GameTimer(timer.nanos());
        restored.sample(-200, true);
        restored.sample(-100, false);
        assertEquals(400, restored.nanos());
    }

    @Test
    void displaysUnboundedHours() {
        assertEquals("00:00:00", GameTimer.format(0));
        assertEquals("00:04:27", GameTimer.format(267));
        assertEquals("126:18:34", GameTimer.format(454714));
    }
}
