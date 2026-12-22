package gg.assimilate;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.ColorScheme;

/** Events this member hosts that are due or running, shown above the tabs. */
final class HostAlerts {
    final JPanel view = Ui.column();
    private final EventControls controls;

    HostAlerts(EventControls controls) {
        this.controls = controls;
    }

    void clear() {
        view.removeAll();
        Ui.refresh(view);
    }

    void show(JsonObject state) {
        view.removeAll();
        JsonArray alerts = Json.array(state, "hostAlerts");
        if (alerts.size() > 0) {
            JPanel card = Ui.card(view);
            card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ColorScheme.BRAND_ORANGE), new EmptyBorder(6, 6, 6, 6)));
            Ui.heading(card, "Host", ColorScheme.BRAND_ORANGE);
            for (JsonElement alert : alerts) {
                addAlert(card, alert.getAsJsonObject());
            }
        }
        Ui.refresh(view);
    }

    private void addAlert(JPanel card, JsonObject event) {
        boolean running = Json.number(event, "startedAt") > 0;
        Ui.heading(card, Json.string(event, "title"));
        Ui.text(card, running ? "Running" : "Time to Start");
        JPanel buttons = Ui.buttonRow(card);
        if (running) {
            controls.addEnd(buttons, event);
        } else {
            controls.addStart(buttons, event);
            controls.addSnooze(buttons, event);
        }
    }
}
