package gg.assimilate;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.UUID;
import java.util.function.Consumer;

/** A drop that counts for an event. Keeps the link it was earned with, so it always goes to the right character. */
final class EventDrop {
    final ClanLink link;
    final String itemName;
    final long timestamp;
    private final String id = UUID.randomUUID().toString(); // the same on every retry, so it only counts once
    private final String source;
    private final int itemId;
    private final int quantity;
    private final Screenshot screenshot; // null when no event asks for one
    private final Consumer<String> onResult;

    EventDrop(ClanLink link, String source, int itemId, String itemName, int quantity, long timestamp,
              Screenshot screenshot, Consumer<String> onResult) {
        this.link = link;
        this.source = source;
        this.itemId = itemId;
        this.itemName = itemName;
        this.quantity = quantity;
        this.timestamp = timestamp;
        this.screenshot = screenshot;
        this.onResult = onResult;
    }

    /** Shows the member what happened. Safe to call from any thread. */
    void tellMember(String message) {
        onResult.accept(message);
    }

    /** The site's JSON format. */
    JsonObject toJson() throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("dropId", id);
        body.addProperty("source", source);
        body.addProperty("itemId", itemId);
        body.addProperty("qty", quantity);
        body.addProperty("ts", timestamp);
        if (screenshot != null) {
            body.addProperty("screenshot", screenshot.toBase64());
        }
        return body;
    }
}
