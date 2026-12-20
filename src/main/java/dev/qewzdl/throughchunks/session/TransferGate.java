package dev.qewzdl.throughchunks.session;

final class TransferGate {
    private static final long RETRY_DELAY_MS = 1000;
    private boolean busy;
    private long retryAt;

    boolean busy() { return busy; }

    boolean canRequest(long now, long readyAt) {
        return !busy && now >= readyAt && now >= retryAt;
    }

    boolean begin(long now, boolean random, long readyAt) {
        if (busy || random && !canRequest(now, readyAt)) return false;
        busy = true;
        return true;
    }

    void finish(long now, boolean failedRandom) {
        busy = false;
        if (failedRandom) retryAt = now + RETRY_DELAY_MS;
    }
}
