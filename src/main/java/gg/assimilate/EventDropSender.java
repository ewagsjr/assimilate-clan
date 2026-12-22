package gg.assimilate;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Function;

/** Event drops waiting to be sent, in memory only. Used on the worker thread. Times are in epoch seconds. */
final class EventDropSender {
    private static final int MAX_PENDING = 20;
    /** The site refuses drops older than an hour. */
    private static final long MAX_AGE = 3_500;
    private static final long FIRST_RETRY = 5;
    private static final long MAX_RETRY = 300;

    private final Function<ClanLink, ApiClient> clients;
    private final Deque<EventDrop> pending = new ArrayDeque<>();
    private long nextSend;
    private int failures;

    EventDropSender(Function<ClanLink, ApiClient> clients) {
        this.clients = clients;
    }

    void add(EventDrop drop) {
        if (pending.size() >= MAX_PENDING) {
            giveUp(pending.removeFirst(), "too many drops are waiting.");
        }
        pending.addLast(drop);
    }

    void clear() {
        pending.clear();
        nextSend = 0;
        failures = 0;
    }

    /** Sends everything that is due. True if a drop counted, which can change what counts next. */
    boolean send(long now) {
        boolean counted = false;
        while (!pending.isEmpty() && now >= nextSend) {
            EventDrop drop = pending.peekFirst();
            if (now - drop.timestamp > MAX_AGE) {
                giveUp(pending.removeFirst(), "the clan site could not be reached.");
                continue;
            }
            try {
                JsonObject result = clients.apply(drop.link).upload("/api/plugin/drops", drop.toJson());
                pending.removeFirst();
                failures = 0;
                counted |= showResult(drop, result);
            } catch (IOException e) {
                if (ApiClient.isTemporary(e)) {
                    nextSend = now + Math.min(MAX_RETRY, FIRST_RETRY << Math.min(6, failures));
                    failures++;
                } else {
                    giveUp(pending.removeFirst(), e.getMessage());
                }
            } catch (RuntimeException e) {
                giveUp(pending.removeFirst(), "something went wrong."); // one bad drop must not block the rest
            }
        }
        return counted;
    }

    private static boolean showResult(EventDrop drop, JsonObject result) {
        JsonArray events = Json.array(result, "events");
        if (events.size() > 0) {
            boolean scored = false;
            List<String> titles = new ArrayList<>();
            for (JsonElement element : events) {
                JsonObject event = element.getAsJsonObject();
                titles.add(Json.string(event, "title"));
                scored |= Json.number(event, "points") > 0;
            }
            String names = String.join(", ", titles);
            String review = scored ? "" : " - waiting on review"; // worded like the game's "Valuable drop" message
            drop.tellMember("Event drop: " + drop.itemName + " (" + names + ")" + review);
        }
        JsonArray missing = Json.array(result, "needsScreenshot");
        if (missing.size() > 0) {
            giveUp(drop, "the event needs a screenshot.");
        }
        return events.size() > 0;
    }

    private static void giveUp(EventDrop drop, String reason) {
        drop.tellMember("Event drop failed: " + drop.itemName + " - " + reason);
    }
}
