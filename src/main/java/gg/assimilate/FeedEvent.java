package gg.assimilate;

import java.time.Instant;

/** One report for the clan feed. The field names are the site's JSON format. */
final class FeedEvent {
    final String type;
    final String item;
    final Integer itemId; // null when the report is not about an item
    final int qty;
    final long value;
    final String boss;
    final long ts;

    FeedEvent(String type, String item, Integer itemId, int qty, long value, String boss, long ts) {
        this.type = type;
        this.item = item;
        this.itemId = itemId;
        this.qty = qty;
        this.value = value;
        this.boss = boss;
        this.ts = ts;
    }

    static FeedEvent message(String type, String item) {
        return new FeedEvent(type, item, null, 1, 0, "", Instant.now().getEpochSecond());
    }

    static boolean reportDrop(long unitPrice, int quantity, long minimum) {
        return quantity > 0 && unitPrice >= 0 && unitPrice * quantity >= minimum;
    }
}
