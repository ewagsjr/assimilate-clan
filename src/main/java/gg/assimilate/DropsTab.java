package gg.assimilate;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.awt.Color;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.swing.JPanel;
import net.runelite.client.ui.ColorScheme;

/** Events that track drops: whether this character can score in each one, and which drops count. */
final class DropsTab {
    private static final Color ELIGIBLE_COLOR = new Color(110, 205, 145);
    private static final Color NOT_ELIGIBLE_COLOR = new Color(230, 120, 110);
    /** Longer lists fold, since some bosses have over 20 drops that count. */
    private static final int MAX_INLINE_ITEMS = 4;

    final JPanel view = Ui.column();
    private final AssimilateConfig config;
    private final RefreshBar refreshBar;
    private final JPanel settingNotice = Ui.column();
    private final Set<String> opened = new HashSet<>(); // kept through refreshes

    DropsTab(ClanActions actions, AssimilateConfig config) {
        this.config = config;
        refreshBar = new RefreshBar("Event Drops", "Refresh Event Drops", actions::refreshDrops);
        JPanel card = Ui.card(settingNotice);
        Ui.heading(card, "Submit Event Drops is off", ColorScheme.BRAND_ORANGE);
        Ui.text(card, "Turn it on in the plugin settings, or your drops won't be sent.");
    }

    void finishRefresh(String message) {
        refreshBar.finish(message);
    }

    void updateSharing() {
        settingNotice.setVisible(!SharingOption.EVENT_DROPS.enabled(config));
    }

    void show(JsonObject state) {
        Ui.addRow(view, refreshBar.view);
        long now = Instant.now().getEpochSecond();
        List<JsonObject> events = new ArrayList<>();
        for (JsonElement element : Json.array(state, "dropEvents")) {
            JsonObject event = element.getAsJsonObject();
            if (Json.number(event, "ends") > now) {
                events.add(event);
            }
        }
        if (events.isEmpty()) {
            Ui.emptyState(view, "No drop events", "Events that track drops, such as a bingo, will show here.");
            return;
        }
        Ui.addRow(view, settingNotice);
        updateSharing();
        events.forEach(event -> addEvent(event, now));
    }

    private void addEvent(JsonObject event, long now) {
        JPanel card = Ui.card(view);
        Ui.heading(card, Json.string(event, "title"));
        boolean eligible = Json.flag(event, "eligible");
        Ui.tag(card, eligible ? "Eligible" : "Not Eligible", eligible ? ELIGIBLE_COLOR : NOT_ELIGIBLE_COLOR);
        if (!eligible) {
            Ui.text(card, Json.string(event, "reason"));
        }
        long starts = Json.number(event, "starts");
        Ui.text(card, starts > now ? "Starts " + Format.startTime(starts)
            : Format.timeLeft(Json.number(event, "ends") - now) + " left");
        if (!eligible) {
            return;
        }
        String team = Json.string(event, "team");
        if (!team.isEmpty()) {
            Ui.text(card, "Team: " + team);
        }
        if (Json.flag(event, "proof")) {
            Ui.text(card, "A screenshot is sent with each drop.");
        }
        addDrops(card, event, now);
    }

    private void addDrops(JPanel card, JsonObject event, long now) {
        List<JsonObject> open = new ArrayList<>();
        List<JsonObject> done = new ArrayList<>();
        for (JsonElement element : Json.array(event, "drops")) {
            JsonObject drop = element.getAsJsonObject();
            (Json.flag(drop, "done") ? done : open).add(drop);
        }
        String eventId = Json.string(event, "id");
        if (!open.isEmpty()) {
            Ui.heading(card, "Drops That Count");
            open.forEach(drop -> addDrop(card, eventId, drop, now, ColorScheme.TEXT_COLOR));
        } else {
            Ui.text(card, done.isEmpty() ? "No drops are listed yet." : "You've finished every drop.");
        }
        if (!done.isEmpty()) {
            Ui.heading(card, "Done · " + done.size() + " of " + (open.size() + done.size()));
            done.forEach(drop -> addDrop(card, eventId, drop, now, ColorScheme.LIGHT_GRAY_COLOR));
        }
    }

    private void addDrop(JPanel card, String eventId, JsonObject drop, long now, Color color) {
        List<String> items = new ArrayList<>();
        Json.array(drop, "items").forEach(item -> items.add(item.getAsString()));
        String source = Json.string(drop, "source");
        long points = Json.number(drop, "points");
        long starts = Json.number(drop, "starts"); // only sent when it opens later than its event
        String details = (points > 1 ? " · " + points + " points" : "")
            + (starts > now ? " · starts " + Format.startTime(starts) : "");
        if (items.size() <= MAX_INLINE_ITEMS) {
            Foldout.addPlain(card, source + " · " + String.join(", ", items) + details, color);
            return;
        }
        // Rows have no ID, and one source can have several.
        String key = String.join("|", eventId, source, String.join("|", items));
        String title = source + " · " + items.size() + " drops" + details;
        Foldout.add(card, title, String.join("\n", items), color, opened.contains(key), open -> {
            if (open) {
                opened.add(key);
            } else {
                opened.remove(key);
            }
        });
    }
}
