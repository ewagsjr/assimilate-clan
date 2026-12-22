package gg.assimilate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.runelite.client.eventbus.EventBus;
import org.junit.Test;

public class CollectionLogImportTest {
    private static final int GODSWORD = 11802;
    private static final int PLATELEGS = 26382;

    @Test
    public void unknownItemsAreIgnoredButExtraSlotsAreAMismatch() {
        CollectionLogImport log = new CollectionLogImport(584, idsThrough(586));
        for (int id = 1; id <= 583; id++) {
            record(log, id);
        }
        record(log, 999);
        assertFalse(log.isReadable());
        record(log, 584);
        assertTrue(log.complete());
        record(log, 585);
        record(log, 586);
        assertFalse("A mismatched log must never be uploaded", log.complete());
        assertTrue(log.countMismatch());
        assertEquals(586, log.toJson(id -> "Item " + id).getAsJsonArray("slots").size());
    }

    @Test
    public void prospectorVariantsShareFourSlots() {
        Set<Integer> ids = Set.of(12013, 12014, 12015, 12016, 29472, 29474, 29476, 29478, 2978, 2979);
        CollectionLogImport log = new CollectionLogImport(6, ids);
        ids.forEach(id -> record(log, id));
        assertTrue(log.complete());
        List<Integer> slots = new ArrayList<>();
        for (JsonElement slot : log.toJson(id -> "Item").getAsJsonArray("slots")) {
            slots.add(slot.getAsJsonObject().get("id").getAsInt());
        }
        assertEquals(List.of(2978, 2979, 12013, 12014, 12015, 12016), slots);
    }

    @Test
    public void jsonHoldsOnlyIdsAndNames() {
        CollectionLogImport log = new CollectionLogImport(2, Set.of(GODSWORD, PLATELEGS));
        log.record(new Object[]{4100, PLATELEGS, 4});
        log.record(new Object[]{4100, GODSWORD, 0}); // not unlocked
        assertEquals("Read 1 of 2 slots. Nothing sent.", log.incompleteMessage());
        assertThrows(IllegalStateException.class, () -> log.toJson(id -> "Item"));
        record(log, GODSWORD);
        assertEquals("{\"slots\":[{\"id\":11802,\"name\":\"Armadyl godsword\"},{\"id\":26382,\"name\":\"Torva platelegs\"}]}",
            log.toJson(id -> id == GODSWORD ? "Armadyl godsword" : "Torva platelegs").toString());
        assertThrows(IllegalStateException.class, () -> log.toJson(id -> "null"));
    }

    @Test
    public void malformedArgumentsAreIgnored() {
        CollectionLogImport log = new CollectionLogImport(1, idsThrough(10));
        log.record(null);
        log.record(new Object[]{4100, 1});
        log.record(new Object[]{4100, "1", 1});
        log.record(new Object[]{4100, 1_000_001, 1});
        assertFalse(log.isReadable());
    }

    @Test
    public void oversizedLogsAreRefused() {
        CollectionLogImport log = new CollectionLogImport(2_000, idsThrough(3_000));
        for (int id = 1; id <= 3_000; id++) {
            record(log, id);
        }
        assertFalse(log.isReadable());
        assertThrows(IllegalArgumentException.class, () -> new CollectionLogImport(2_001, Set.of()));
        assertThrows(IllegalArgumentException.class, () -> new CollectionLogImport(0, Set.of()));
    }

    @Test
    public void approvalIsForOneSessionAndOneAnswer() {
        CollectionLogImport.Approval approval = approval();
        assertTrue(approval.matches(3, 301, "own rsn"));
        assertFalse(approval.matches(4, 301, "Own RSN"));
        assertFalse(approval.matches(3, 302, "Own RSN"));
        assertFalse(approval.matches(3, 301, "Other RSN"));
        assertTrue(approval.decide(true, 3, 301, "Own RSN"));
        assertFalse("Used twice", approval.decide(true, 3, 301, "Own RSN"));
    }

    @Test
    public void refusedOrStaleApprovalCannotBeUsedLater() {
        CollectionLogImport.Approval canceled = approval();
        assertFalse(canceled.decide(false, 3, 301, "Own RSN"));
        assertFalse(canceled.decide(true, 3, 301, "Own RSN"));
        CollectionLogImport.Approval changedWorld = approval();
        assertFalse(changedWorld.decide(true, 3, 302, "Own RSN"));
        assertFalse(changedWorld.decide(true, 3, 301, "Own RSN"));
    }

    @Test
    public void runeLiteAcceptsThePluginsEventMethods() {
        new EventBus().register(new AssimilatePlugin());
    }

    private static CollectionLogImport.Approval approval() {
        return new CollectionLogImport.Approval(3, 301, "Own RSN");
    }

    private static Set<Integer> idsThrough(int last) {
        return IntStream.rangeClosed(1, last).boxed().collect(Collectors.toSet());
    }

    private static void record(CollectionLogImport log, int id) {
        log.record(new Object[]{4100, id, 1});
    }
}
