package gg.assimilate;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.awt.Color;
import java.awt.Component;
import java.text.NumberFormat;
import java.time.Instant;
import java.util.Locale;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JSeparator;
import net.runelite.client.ui.ColorScheme;

/** Weekly standings, then events from the last day through the next week. */
final class EventsTab {
    private static final Color SPLIT_COLOR = new Color(110, 205, 145);
    private static final Color FFA_COLOR = new Color(230, 185, 95);
    private static final long DAY = 86_400;
    /** Loot picks lock this long after the start, even if the host never pressed Start. */
    private static final long LATE_START = 1_800;
    /** A started event may run this far past its planned end. */
    private static final long OVERTIME = 1_800;
    private static final int MAX_LEADERS = 5;

    final JPanel view = Ui.column();
    private final Component dialogParent;
    private final ClanActions actions;
    private final EventControls controls;

    EventsTab(Component dialogParent, ClanActions actions, EventControls controls) {
        this.dialogParent = dialogParent;
        this.actions = actions;
        this.controls = controls;
    }

    void show(JsonObject state) {
        long now = Instant.now().getEpochSecond();
        for (JsonElement competition : Json.array(state, "weeklyCompetitions")) {
            addCompetition(competition.getAsJsonObject(), now);
        }
        boolean empty = true;
        for (JsonElement element : Json.array(state, "events")) {
            JsonObject event = element.getAsJsonObject();
            long start = Json.number(event, "start");
            if (start >= now - DAY && start <= now + 7 * DAY) {
                addEvent(view, event, now, false);
                empty = false;
            }
        }
        if (empty) {
            Ui.emptyState(view, "No upcoming events", "Check back for the next clan event.");
        }
    }

    /** Sample cards look the same, but every button is disabled. */
    void addEvent(JPanel column, JsonObject event, long now, boolean sample) {
        JPanel card = Ui.card(column);
        if (sample) {
            Ui.heading(card, DevTools.SAMPLE_LABEL, ColorScheme.BRAND_ORANGE);
        }
        long start = Json.number(event, "start");
        long going = Json.number(Json.object(event, "counts"), "going");
        Ui.heading(card, Json.string(event, "title"));
        Ui.text(card, Format.startTime(start) + " · " + Json.string(event, "hostName") + "\n"
            + (going == 0 ? "No one yet" : going + " Going"));

        String loot = Json.string(Json.object(event, "fields"), "loot");
        addLootTag(card, loot);

        boolean memberPicks = loot.equals("vote");
        boolean started = Json.number(event, "startedAt") > 0;
        boolean live = started || now >= start + LATE_START;
        boolean ended = Json.number(event, "endedAt") > 0
            || now >= start + Json.number(event, "minutes") * 60 + (started ? OVERTIME : 0);
        boolean pickLocked = memberPicks && live && Json.string(event, "mine").equals("going")
            && !Json.string(event, "minePick").isEmpty();
        addReplies(card, event, memberPicks, live, ended, pickLocked);
        if (pickLocked || ended) {
            Ui.text(card, "Your pick is locked: " + currentPick(event));
        } else if (live && memberPicks) {
            Ui.text(card, "Late join: your pick locks immediately");
        }
        if (Json.flag(event, "canControl") && started && !ended) {
            controls.addEnd(Ui.buttonRow(card), event);
        }
        addDrops(card, Json.array(event, "drops"));
        if (sample) {
            Ui.disableButtons(card);
        }
    }

    private static void addLootTag(JPanel card, String loot) {
        if (loot.equals("vote")) {
            Ui.tag(card, "Each Player Picks", ColorScheme.BRAND_ORANGE);
        } else if (loot.equals("split")) {
            Ui.tag(card, "Split", SPLIT_COLOR);
        } else {
            Ui.tag(card, "FFA", loot.equals("ffa") ? FFA_COLOR : ColorScheme.BRAND_ORANGE);
        }
    }

    private void addReplies(JPanel card, JsonObject event, boolean memberPicks, boolean live, boolean ended,
                            boolean pickLocked) {
        JPanel row = Ui.buttonRow(card);
        boolean canChange = !ended && !pickLocked;
        if (memberPicks) {
            addReply(row, event, "Split", new Reply("going", "split", SPLIT_COLOR), canChange, live);
            addReply(row, event, "FFA", new Reply("going", "ffa", FFA_COLOR), canChange, live);
        } else {
            addReply(row, event, "Going", new Reply("going", "", ColorScheme.BRAND_ORANGE), !ended, false);
        }
        addReply(row, event, "Maybe", new Reply("maybe", "", ColorScheme.BRAND_ORANGE), canChange, false);
        addReply(row, event, "Can't", new Reply("no", "", ColorScheme.BRAND_ORANGE), canChange, false);
    }

    private void addReply(JPanel row, JsonObject event, String title, Reply reply, boolean enabled, boolean late) {
        JButton button = Ui.button(row, title, () -> {
            if (!late || Dialogs.confirmLateJoin(dialogParent)) {
                actions.send("/api/plugin/rsvp", reply.body(event));
            }
        });
        button.setEnabled(enabled);
        if (reply.isCurrent(event)) {
            Ui.highlight(button, reply.color);
        }
    }

    private static String currentPick(JsonObject event) {
        String pick = Json.string(event, "minePick");
        if (pick.isEmpty()) {
            return Format.titleCase(Json.string(event, "mine"));
        }
        return pick.equals("ffa") ? "FFA" : "Split";
    }

    private static void addDrops(JPanel card, JsonArray drops) {
        if (drops.size() == 0) {
            return;
        }
        JSeparator divider = new JSeparator();
        divider.setForeground(ColorScheme.MEDIUM_GRAY_COLOR);
        Ui.addRow(card, divider);
        for (JsonElement element : drops) {
            JsonObject drop = element.getAsJsonObject();
            long ways = Json.number(drop, "ways");
            String item = Format.titleCase(Json.string(drop, "item"));
            Ui.heading(card, item + " · " + Format.gp(Json.number(drop, "value")));
            Ui.text(card, Json.string(drop, "name"));
            if (ways > 0) {
                Ui.text(card, Format.gp(Json.number(drop, "share")) + " each · " + ways + " ways", SPLIT_COLOR);
            } else {
                Ui.text(card, "FFA", FFA_COLOR);
            }
        }
    }

    private void addCompetition(JsonObject competition, long now) {
        long secondsLeft = Json.number(competition, "end") - now;
        if (secondsLeft <= 0) {
            return;
        }
        boolean skill = Json.string(competition, "kind").equals("skill");
        JPanel card = Ui.card(view);
        Ui.heading(card, skill ? "Skill of the Week" : "Boss of the Week");
        Ui.text(card, Json.string(competition, "title"));
        Ui.text(card, "Wise Old Man · " + Format.timeLeft(secondsLeft) + " left");

        JsonArray leaders = Json.array(competition, "leaders");
        if (leaders.size() == 0) {
            Ui.text(card, "No standings yet");
        }
        NumberFormat numbers = NumberFormat.getIntegerInstance(Locale.US);
        for (int i = 0; i < Math.min(MAX_LEADERS, leaders.size()); i++) {
            JsonObject leader = leaders.get(i).getAsJsonObject();
            Ui.text(card, Json.number(leader, "place") + ". " + Json.string(leader, "name") + " · "
                + numbers.format(Json.number(leader, "gained")) + (skill ? " XP" : " KC"));
        }
        long place = Json.number(competition, "ownPlace");
        Ui.text(card, place == 0 ? "Your linked RSN is not listed." : "Your place: #" + place);
    }

    /** One answer a member can give. The loot pick is empty when it does not apply. */
    private static final class Reply {
        final String status;
        final String pick;
        final Color color;

        Reply(String status, String pick, Color color) {
            this.status = status;
            this.pick = pick;
            this.color = color;
        }

        boolean isCurrent(JsonObject event) {
            return Json.string(event, "mine").equals(status)
                && (pick.isEmpty() || Json.string(event, "minePick").equals(pick));
        }

        JsonObject body(JsonObject event) {
            JsonObject body = new JsonObject();
            body.addProperty("id", Json.string(event, "id"));
            body.addProperty("status", status);
            if (!pick.isEmpty()) {
                body.addProperty("pick", pick);
            }
            return body;
        }
    }
}
