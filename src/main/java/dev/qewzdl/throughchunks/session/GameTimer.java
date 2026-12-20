package dev.qewzdl.throughchunks.session;

import java.util.Locale;

public final class GameTimer {
    private long accumulated;
    private long last;
    private boolean running;

    public GameTimer(long accumulated) { this.accumulated = accumulated; }

    public void sample(long now, boolean active) {
        if (running) accumulated += now - last;
        last = now;
        running = active;
    }

    public long nanos() { return accumulated; }
    public boolean running() { return running; }

    public static String format(long seconds) {
        return String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
    }
}
