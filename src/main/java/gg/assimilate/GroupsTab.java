package gg.assimilate;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.ColorScheme;

/** Open LFG groups, with seats to join or leave. */
final class GroupsTab {
    final JPanel view = Ui.column();
    private final ClanActions actions;
    private final RefreshBar refreshBar;

    GroupsTab(ClanActions actions) {
        this.actions = actions;
        refreshBar = new RefreshBar("Groups", "Refresh LFG", actions::refreshGroups);
    }

    void finishRefresh(String message) {
        refreshBar.finish(message);
    }

    void show(JsonObject state) {
        Ui.addRow(view, refreshBar.view);
        JsonObject board = Json.object(state, "lfg");
        JsonArray groups = Json.array(board, "groups");
        if (Json.flag(board, "down")) {
            Ui.emptyState(view, "Groups unavailable", "Try again soon.");
        } else if (groups.size() == 0) {
            Ui.emptyState(view, "No open groups", "Post a group to get started.");
        }
        JsonObject roleSets = Json.object(state, "roleSets");
        for (JsonElement element : groups) {
            JsonObject group = element.getAsJsonObject();
            addGroup(group, roleSets.has(Json.string(group, "activity")));
        }
    }

    private void addGroup(JsonObject group, boolean hasRoles) {
        JPanel card = Ui.card(view);
        JsonArray seats = Json.array(group, "seats");
        long size = Json.number(group, "size");
        Ui.heading(card, Json.string(group, "title"));
        Ui.text(card, "World " + Json.string(group, "world") + " · " + seats.size() + "/" + size);

        boolean joined = false;
        for (JsonElement element : seats) {
            JsonObject seat = element.getAsJsonObject();
            joined |= Json.flag(seat, "me");
            Ui.text(card, Json.string(seat, "name") + (hasRoles ? " · " + role(seat) : ""));
        }
        JsonArray needs = Json.array(group, "needs");
        for (int open = 0; open < size - seats.size(); open++) {
            addOpenSeat(card, hasRoles && open < needs.size() ? " · " + needs.get(open).getAsString() : "");
        }

        JPanel buttons = Ui.buttonRow(card);
        if (joined) {
            Ui.button(buttons, "Leave", () -> send(group, "leave", ""));
        } else if (Json.string(group, "status").equals("open")) {
            Ui.button(buttons, "Join", () -> send(group, "join", "player"));
            if (Json.number(group, "learnerCap") > 0) {
                Ui.button(buttons, "Join as Learner", () -> send(group, "join", "learner"));
            }
        }
    }

    private void send(JsonObject group, String operation, String kind) {
        JsonObject body = new JsonObject();
        body.addProperty("id", Json.string(group, "id"));
        body.addProperty("kind", kind);
        actions.send("/api/plugin/lfg/" + operation, body);
    }

    private static void addOpenSeat(JPanel card, String role) {
        JLabel seat = Ui.smallLabel("Open" + role);
        seat.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createDashedBorder(ColorScheme.MEDIUM_GRAY_COLOR), new EmptyBorder(4, 6, 4, 6)));
        Ui.addRow(card, seat);
    }

    private static String role(JsonObject seat) {
        if (Json.string(seat, "kind").equals("learner")) {
            return "Learner";
        }
        String assigned = Json.string(seat, "assigned");
        if (!assigned.isEmpty()) {
            return assigned;
        }
        List<String> roles = new ArrayList<>();
        for (JsonElement role : Json.array(seat, "roles")) {
            roles.add(role.getAsString());
        }
        return String.join(", ", roles);
    }
}
