package gg.assimilate;

import com.google.gson.JsonObject;
import java.awt.Component;
import java.util.EnumMap;
import java.util.Map;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import net.runelite.client.ui.ColorScheme;

/** The linked character, collection log import and what is being shared. Sharing is changed in settings. */
final class AccountTab {
    final JPanel view = Ui.column();
    private final Component dialogParent;
    private final ClanActions actions;
    private final AssimilateConfig config;
    private final Map<SharingOption, JLabel> sharingLabels = new EnumMap<>(SharingOption.class);
    private final JLabel minimumLabel = Ui.smallLabel("");
    private JButton turnOffButton; // null while no account is shown

    AccountTab(Component dialogParent, ClanActions actions, AssimilateConfig config) {
        this.dialogParent = dialogParent;
        this.actions = actions;
        this.config = config;
        minimumLabel.setForeground(ColorScheme.TEXT_COLOR);
    }

    static String rank(JsonObject profile) {
        return Json.string(Json.object(profile, "rank"), "label");
    }

    void clear() {
        view.removeAll();
        sharingLabels.clear();
        turnOffButton = null;
    }

    void show(JsonObject profile) {
        JPanel account = Ui.card(view);
        Ui.heading(account, Json.string(profile, "name"));
        Ui.text(account, Json.string(profile, "rsn"));
        Ui.text(account, "Rank: " + rank(profile));

        JPanel collectionLog = Ui.card(view);
        Ui.heading(collectionLog, "Collection Log Showcase");
        Ui.text(collectionLog, "Open your in-game Collection Log, then click Preview Collection Log below. "
            + "Nothing is uploaded until you choose Save Collection Log.");
        Ui.button(Ui.buttonRow(collectionLog), "Preview Collection Log", actions::previewCollectionLog);

        addSharing(Ui.card(view));

        JButton unlink = Ui.button(Ui.buttonRow(view), "Unlink", () -> {
            if (Dialogs.confirmUnlink(dialogParent)) {
                actions.unlink();
            }
        });
        unlink.setForeground(ColorScheme.PROGRESS_ERROR_COLOR);
    }

    void updateSharing() {
        if (turnOffButton == null) {
            return;
        }
        sharingLabels.forEach((option, label) -> {
            boolean on = option.enabled(config);
            label.setText(option.label + ": " + (on ? "On" : "Off"));
            label.setForeground(on ? ColorScheme.TEXT_COLOR : ColorScheme.LIGHT_GRAY_COLOR);
        });
        minimumLabel.setText("Minimum Drop Value: " + Format.exactGp(config.minimumValue()));
        turnOffButton.setEnabled(!SharingOption.turnedOn(config).isEmpty());
    }

    private void addSharing(JPanel card) {
        Ui.heading(card, "Data Sharing");
        for (SharingOption option : SharingOption.values()) {
            JLabel label = Ui.smallLabel("");
            sharingLabels.put(option, label);
            Ui.addRow(card, label);
        }
        Ui.addRow(card, minimumLabel);
        turnOffButton = Ui.button(Ui.buttonRow(card), "Turn Off All Sharing", actions::turnOffSharing);
        Ui.button(Ui.buttonRow(card), "Open Plugin Settings", actions::openSettings);
        updateSharing();
    }
}
