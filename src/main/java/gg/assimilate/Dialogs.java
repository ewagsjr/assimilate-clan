package gg.assimilate;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.awt.BorderLayout;
import java.awt.Component;
import java.util.List;
import java.util.stream.Collectors;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

/** Every question the plugin asks before it sends, removes or turns off something. */
final class Dialogs {
    private Dialogs() {
    }

    static boolean confirmUnlink(Component parent) {
        return choose(parent, "Unlink", wrapped("Unlink RuneLite From This Account?", 40),
            JOptionPane.WARNING_MESSAGE, "Continue", "Cancel", "Cancel");
    }

    static boolean confirmTurnOffSharing(Component parent, List<SharingOption> on) {
        return choose(parent, "Turn Off All Sharing?", wrapped(turnOffMessage(on), 34),
            JOptionPane.QUESTION_MESSAGE, "Turn Everything Off", "Keep These On", "Turn Everything Off");
    }

    static boolean confirmCollectionLog(Component parent, String character, String site, JsonObject log) {
        return choose(parent, "Preview Collection Log Import", collectionLogPreview(character, site, log),
            JOptionPane.WARNING_MESSAGE, "Save Collection Log", "Cancel", "Cancel");
    }

    static boolean confirmEndEvent(Component parent) {
        return JOptionPane.showConfirmDialog(parent, "End This Event For Everyone?", "End Event",
            JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION;
    }

    static boolean confirmLateJoin(Component parent) {
        return JOptionPane.showConfirmDialog(parent,
            "This Event Has Started. Your Loot Pick Locks As Soon As You Join. Join Anyway?", "Late Join",
            JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION;
    }

    static void showCollectionLogMismatch(Component parent, int expected, JsonObject log) {
        JsonArray slots = Json.array(log, "slots");
        String message = "Game shows " + expected + " unlocks; captured " + slots.size() + " item IDs.\n"
            + "Compare this list with your log. Nothing will be uploaded.";
        JOptionPane.showMessageDialog(parent, withItems(summary(message, 3, 42), slots),
            "Collection Log Count Mismatch", JOptionPane.WARNING_MESSAGE);
    }

    static String turnOffMessage(List<SharingOption> on) {
        String names = on.stream().map(option -> option.label).collect(Collectors.joining(", "));
        return "These are still on:\n\n" + names + "\n\nTurn them off too?";
    }

    static JPanel collectionLogPreview(String character, String site, JsonObject log) {
        JsonArray slots = Json.array(log, "slots");
        String message = character + " · " + slots.size() + " unlocked slots\n\n"
            + "Only the listed item names and IDs are sent to " + site + ". "
            + "This replaces the saved log for this character. "
            + "To view or manage your saved log, open the clan website in your browser, sign in with Discord, "
            + "then go to Settings → RuneLite → Collection Log Showcase. "
            + "Saving does not publish it or post to the clan feed.\n\n"
            + AssimilateConfig.THIRD_PARTY_WARNING;
        return withItems(summary(message, 10, 34), slots);
    }

    /** Sized for its wrapped lines. Swing otherwise measures the text unwrapped and cuts off the buttons. */
    static JTextArea wrapped(String message, int columns) {
        JTextArea text = summary(message, 0, columns);
        text.setSize(text.getPreferredSize().width, Short.MAX_VALUE);
        text.setPreferredSize(text.getPreferredSize());
        return text;
    }

    private static boolean choose(Component parent, String title, Component body, int messageType,
                                  String yes, String no, String initial) {
        return JOptionPane.showOptionDialog(parent, body, title, JOptionPane.YES_NO_OPTION, messageType, null,
            new Object[]{yes, no}, initial) == JOptionPane.YES_OPTION;
    }

    private static JTextArea summary(String message, int rows, int columns) {
        JTextArea text = new JTextArea(message, rows, columns);
        text.setEditable(false);
        text.setOpaque(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        return text;
    }

    private static JPanel withItems(JTextArea summary, JsonArray slots) {
        JTextArea items = new JTextArea(12, 34);
        for (JsonElement element : slots) {
            JsonObject slot = element.getAsJsonObject();
            items.append(Json.string(slot, "name") + " (" + Json.number(slot, "id") + ")\n");
        }
        items.setEditable(false);
        items.setCaretPosition(0);

        JPanel content = new JPanel(new BorderLayout(0, 8));
        content.setOpaque(false);
        content.add(summary, BorderLayout.NORTH);
        content.add(new JScrollPane(items), BorderLayout.CENTER);
        return content;
    }
}
