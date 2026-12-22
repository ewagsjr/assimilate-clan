package gg.assimilate;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.time.Instant;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import net.runelite.client.ui.ColorScheme;

/** A tab of made-up cards for checking the layout. Only the local launcher in src/test can turn it on. */
final class DevTools {
    static final String SAMPLE_LABEL = "SAMPLE · LOCAL ONLY";
    private static volatile boolean localLaunch;

    private final JTabbedPane tabs;
    private final EventsTab events;
    private final GroupsTab groups;
    private final JPanel sampleEvents = Ui.column();
    private final JPanel sampleGroups = Ui.column();

    DevTools(JTabbedPane tabs, EventsTab events, GroupsTab groups) {
        this.tabs = tabs;
        this.events = events;
        this.groups = groups;
        JPanel view = Ui.column();
        JPanel card = Ui.card(view);
        Ui.heading(card, "Local sample data", ColorScheme.BRAND_ORANGE);
        Ui.text(card, "Preview sample cards in Events and LFG. "
            + "Samples are read-only, stay in memory, and do not change live data.");
        Ui.button(Ui.buttonRow(card), "Add Sample Event", this::showSampleEvent);
        Ui.button(Ui.buttonRow(card), "Add Sample LFG", this::showSampleGroup);
        Ui.button(Ui.buttonRow(card), "Clear Samples", this::clearSamples);
        Ui.addFiller(view);
        tabs.addTab("Dev Tools", view);
    }

    static void markLocalLaunch() {
        localLaunch = true;
    }

    static boolean enabled(boolean developerMode) {
        return enabled(localLaunch, developerMode);
    }

    static boolean enabled(boolean localLaunch, boolean developerMode) {
        return localLaunch && developerMode;
    }

    /** Puts the samples below whatever the tabs now show. */
    void addSamples() {
        Ui.addRow(events.view, sampleEvents);
        Ui.addRow(groups.view, sampleGroups);
    }

    private void showSampleEvent() {
        long now = Instant.now().getEpochSecond();
        sampleEvents.removeAll();
        events.addEvent(sampleEvents, sampleEvent(now), now, true);
        select(events.view);
    }

    private void showSampleGroup() {
        sampleGroups.removeAll();
        groups.addGroup(sampleGroups, sampleGroup(), true, true);
        select(groups.view);
    }

    private void clearSamples() {
        sampleEvents.removeAll();
        sampleGroups.removeAll();
        Ui.refresh(events.view);
        Ui.refresh(groups.view);
    }

    private void select(JPanel view) {
        tabs.setSelectedComponent(view);
        Ui.refresh(view);
    }

    private static JsonObject sampleEvent(long now) {
        JsonObject fields = new JsonObject();
        fields.addProperty("loot", "vote");
        JsonObject counts = new JsonObject();
        counts.addProperty("going", 3);

        JsonObject event = new JsonObject();
        event.addProperty("title", "Sample Nex Event");
        event.addProperty("hostName", "Sample Host");
        event.addProperty("start", now - 300);
        event.addProperty("startedAt", now - 300);
        event.addProperty("minutes", 60);
        event.addProperty("canControl", true);
        event.add("fields", fields);
        event.add("counts", counts);
        return event;
    }

    private static JsonObject sampleGroup() {
        JsonObject host = new JsonObject();
        host.addProperty("name", "Sample Host");
        host.addProperty("assigned", "Tank");
        JsonArray seats = new JsonArray();
        seats.add(host);
        JsonArray needs = new JsonArray();
        needs.add("DPS");

        JsonObject group = new JsonObject();
        group.addProperty("title", "Sample Learner Group");
        group.addProperty("world", 301);
        group.addProperty("size", 4);
        group.addProperty("status", "open");
        group.addProperty("learnerCap", 1);
        group.add("seats", seats);
        group.add("needs", needs);
        return group;
    }
}
