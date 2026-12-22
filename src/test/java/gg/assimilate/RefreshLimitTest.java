package gg.assimilate;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.concurrent.TimeUnit;
import org.junit.Test;

public class RefreshLimitTest {
    @Test
    public void repeatIsRejectedUntilTheAttemptFinishesAndCooldownEnds() {
        RefreshLimit limit = new RefreshLimit();
        long started = 100;
        long finished = started + TimeUnit.SECONDS.toNanos(7);
        assertTrue(limit.tryStart(started));
        assertFalse(limit.tryStart(finished));
        limit.finish(finished);
        assertFalse(limit.tryStart(finished + TimeUnit.SECONDS.toNanos(2)));
        assertTrue(limit.tryStart(finished + TimeUnit.SECONDS.toNanos(5)));
    }
}
