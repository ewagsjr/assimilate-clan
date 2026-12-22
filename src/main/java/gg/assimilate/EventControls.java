package gg.assimilate;

import com.google.gson.JsonObject;
import java.awt.Component;
import javax.swing.JPanel;

/** Start, end and snooze buttons for events this member can control. */
final class EventControls {
    private final Component dialogParent;
    private final ClanActions actions;

    EventControls(Component dialogParent, ClanActions actions) {
        this.dialogParent = dialogParent;
        this.actions = actions;
    }

    void addStart(JPanel row, JsonObject event) {
        Ui.button(row, "Start Event", () -> send(event, "start"));
    }

    void addSnooze(JPanel row, JsonObject event) {
        Ui.button(row, "Snooze 2 Min", () -> send(event, "snooze"));
    }

    void addEnd(JPanel row, JsonObject event) {
        Ui.button(row, "End Event", () -> {
            if (Dialogs.confirmEndEvent(dialogParent)) {
                send(event, "end");
            }
        });
    }

    private void send(JsonObject event, String operation) {
        JsonObject body = new JsonObject();
        body.addProperty("occurrence", Json.number(event, "start"));
        actions.send("/api/plugin/events/" + Json.string(event, "id") + "/" + operation, body);
    }
}
