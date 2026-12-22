package gg.assimilate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FeedQueueTest {
    private final FeedQueue queue = new FeedQueue();

    @Test
    public void dropsMustReachTheMinimumAsAStack() {
        assertFalse(FeedEvent.reportDrop(999_999, 1, 1_000_000));
        assertTrue(FeedEvent.reportDrop(500_000, 2, 1_000_000));
        assertTrue(FeedEvent.reportDrop(2_000_000_000L, 5, 1_000_000));
        assertFalse(FeedEvent.reportDrop(5, 0, 0));
    }

    @Test
    public void onlyOneLimitedBatchIsOutAtATime() {
        addMany(60);
        assertEquals(50, queue.take(100).size());
        assertTrue(queue.take(101).isEmpty());
        queue.success(100);
        assertTrue(queue.take(129).isEmpty());
        assertEquals(10, queue.take(130).size());
    }

    @Test
    public void sameDropWithinSecondsCountsOnce() {
        queue.add(event(1, 100));
        queue.add(event(1, 101));
        queue.add(event(1, 104));
        assertEquals(2, queue.take(104).size());
    }

    @Test
    public void retriesWaitLongerAndKeepTheTimestamp() {
        queue.add(event(1, 100));
        queue.take(100);
        queue.failure(100, true);
        assertTrue(queue.take(104).isEmpty());
        assertEquals(100, queue.take(105).get(0).ts);
        queue.failure(105, true);
        assertTrue(queue.take(114).isEmpty());
        assertEquals(1, queue.take(115).size());
    }

    @Test
    public void rejectedReportsAreDiscarded() {
        queue.add(event(1, 100));
        queue.take(100);
        queue.failure(100, false);
        assertTrue(queue.take(500).isEmpty());
    }

    @Test
    public void clearingLeavesNothingForTheNextCharacter() {
        queue.add(event(1, 100));
        queue.take(100);
        queue.clear();
        assertTrue(queue.take(1_000).isEmpty());
    }

    @Test
    public void oldestReportsAreDroppedWhenFullOrExpired() {
        addMany(510);
        assertEquals("Item 10", queue.take(100).get(0).item);
        queue.success(100);
        assertTrue(queue.take(86_501).isEmpty());
    }

    private void addMany(int count) {
        for (int i = 0; i < count; i++) {
            queue.add(event(i, 100));
        }
    }

    private static FeedEvent event(int number, long timestamp) {
        return new FeedEvent("drop", "Item " + number, number + 1, 1, 1_000_000, "Boss", timestamp);
    }
}
