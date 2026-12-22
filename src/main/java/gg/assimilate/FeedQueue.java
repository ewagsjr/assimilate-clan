package gg.assimilate;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reports waiting to be sent, in memory only. One batch is out at a time, and must end in {@link #success} or
 * {@link #failure} before the next. Times are in epoch seconds.
 */
final class FeedQueue {
    private static final int MAX_PENDING = 500;
    private static final int MAX_BATCH = 50;
    private static final long MAX_AGE = 86_400;
    private static final long SEND_INTERVAL = 30;
    private static final long FIRST_RETRY = 5;
    private static final long MAX_RETRY = 300;
    /** The same drop can arrive through more than one RuneLite event. */
    private static final long DUPLICATE_WINDOW = 3;

    private final Deque<FeedEvent> pending = new ArrayDeque<>();
    private final Map<String, Long> recent = new HashMap<>();
    private List<FeedEvent> inFlight = Collections.emptyList();
    private long nextSend;
    private int failures;

    synchronized void add(FeedEvent event) {
        String key = String.join("|", event.type, event.item, String.valueOf(event.qty),
            String.valueOf(event.value), event.boss);
        recent.values().removeIf(seenAt -> seenAt < event.ts - DUPLICATE_WINDOW);
        if (recent.putIfAbsent(key, event.ts) != null) {
            return;
        }
        if (pending.size() >= MAX_PENDING) {
            pending.removeFirst();
        }
        pending.addLast(event);
    }

    /** The next batch, or empty if one is already out or it is too soon. */
    synchronized List<FeedEvent> take(long now) {
        if (!inFlight.isEmpty() || now < nextSend) {
            return Collections.emptyList();
        }
        pending.removeIf(event -> event.ts < now - MAX_AGE);
        List<FeedEvent> batch = new ArrayList<>();
        while (batch.size() < MAX_BATCH && !pending.isEmpty()) {
            batch.add(pending.removeFirst());
        }
        inFlight = batch;
        return new ArrayList<>(batch);
    }

    synchronized void success(long now) {
        inFlight = Collections.emptyList();
        failures = 0;
        nextSend = now + SEND_INTERVAL;
    }

    /** Waits longer after each failure in a row. */
    synchronized void failure(long now, boolean retry) {
        if (retry) {
            for (int i = inFlight.size() - 1; i >= 0; i--) {
                pending.addFirst(inFlight.get(i));
            }
        }
        inFlight = Collections.emptyList();
        nextSend = now + Math.min(MAX_RETRY, FIRST_RETRY << Math.min(6, failures));
        failures++;
    }

    synchronized void clear() {
        pending.clear();
        recent.clear();
        inFlight = Collections.emptyList();
        nextSend = 0;
        failures = 0;
    }
}
