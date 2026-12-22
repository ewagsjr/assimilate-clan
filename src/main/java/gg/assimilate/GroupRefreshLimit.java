package gg.assimilate;

import java.util.concurrent.TimeUnit;

/** Limits manual LFG refreshes: one request at a time, plus a short cooldown even after a failed attempt. */
final class GroupRefreshLimit {
    private static final long COOLDOWN = TimeUnit.SECONDS.toNanos(5);
    private boolean pending;
    private boolean attempted;
    private long lastFinish;

    synchronized boolean tryStart(long now) {
        if (pending || (attempted && now - lastFinish < COOLDOWN)) {
            return false;
        }
        pending = true;
        return true;
    }

    synchronized void finish(long now) {
        pending = false;
        attempted = true;
        lastFinish = now;
    }
}