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
    /** The site's saved rank proof. Sites that don't keep one leave it out. */
    private static final String SITE_COPY = "rankProof";
    /** How much of the collection log the site has saved. Older sites leave it out. */
    private static final String SITE_LOG = "collectionLog";

    final JPanel view = Ui.column();
    private final Component dialogParent;
    private final ClanActions actions;
    private final AssimilateConfig config;
    private final Map<SharingOption, JLabel> sharingLabels = new EnumMap<>(SharingOption.class);
    private final JLabel minimumLabel = Ui.smallLabel("");
    private JButton turnOffButton; // null while no account is shown
    private JPanel rankCard; // null while no account is shown
    private JsonObject linkedState;
    private RankProof rankProof; // null while no character is being played
    private JPanel logCard; // null while no account is shown
    private int unlockedSlots; // 0 while unknown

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
        rankCard = null;
        logCard = null;
        linkedState = null;
    }

    void show(JsonObject state) {
        linkedState = state;
        JsonObject profile = Json.object(state, "me");
        JPanel account = Ui.card(view);
        Ui.heading(account, Json.string(profile, "name"));
        Ui.text(account, Json.string(profile, "rsn"));
        Ui.text(account, "Rank: " + rank(profile));

        rankCard = Ui.card(view);
        drawRankProfile();

        logCard = Ui.card(view);
        drawCollectionLog();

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

    void showRankProof(RankProof proof) {
        rankProof = proof;
        if (rankCard != null) {
            drawRankProfile();
            Ui.refresh(view);
        }
    }

    /** False if the site does not keep rank proof yet, because there is nothing to update. */
    private boolean isRankProofMissing() {
        return siteKeepsRankProof() && rankProof != null
            && rankProof.isNewerThan(Json.object(linkedState, SITE_COPY));
    }

    void showUnlockedSlots(int count) {
        unlockedSlots = count;
        if (logCard != null) {
            drawCollectionLog();
            Ui.refresh(view);
        }
    }

    boolean isSiteMissingData() {
        return isRankProofMissing() || missingSlots() > 0;
    }

    /** Never negative: an imported log can only be behind the game. */
    private long missingSlots() {
        return siteTracksLog() && unlockedSlots > 0 ? Math.max(0, unlockedSlots - savedSlots()) : 0;
    }

    /** Without a count from the site, nothing can be said about what it has. */
    private boolean siteTracksLog() {
        return linkedState != null && Json.has(Json.object(linkedState, SITE_LOG), "slots");
    }

    private long savedSlots() {
        return Json.number(Json.object(linkedState, SITE_LOG), "slots");
    }

    private void drawCollectionLog() {
        logCard.removeAll();
        Ui.heading(logCard, "Collection Log Showcase");
        long missing = missingSlots();
        if (missing > 0 && savedSlots() == 0) {
            notice(logCard, "The website doesn't have your collection log yet.");
        } else if (missing > 0) {
            notice(logCard, "The website is missing " + missing + (missing == 1 ? " slot." : " slots."));
        } else if (siteTracksLog() && unlockedSlots > 0) {
            Ui.text(logCard, "The website has all of your slots.");
        }
        Ui.text(logCard, "Open your in-game Collection Log, then click Preview Collection Log below. "
            + "Nothing is uploaded until you choose Save Collection Log.");
        Ui.button(Ui.buttonRow(logCard), "Preview Collection Log", actions::previewCollectionLog);
    }

    private static void notice(JPanel card, String message) {
        Ui.text(card, message, ColorScheme.PROGRESS_INPROGRESS_COLOR);
    }

    private boolean siteKeepsRankProof() {
        return linkedState != null && Json.has(linkedState, SITE_COPY);
    }

    private void drawRankProfile() {
        rankCard.removeAll();
        Ui.heading(rankCard, "Rank Profile");
        if (rankProof == null) {
            Ui.text(rankCard, "Loads when you're in game on a standard world.");
            return;
        }
        CombatProgress combat = rankProof.combat();
        Ui.text(rankCard, "Combat Achievements: " + (combat == null ? "Loading" : combat.tierLabel()));
        Ui.text(rankCard, "Awakened Bosses: " + (combat == null ? "Loading" : combat.awakenedLabel()));
        Ui.text(rankCard, "Blorva: " + seen(GearProof.BLORVA));
        Ui.text(rankCard, "Radiant: " + seen(GearProof.RADIANT));
        if (!rankProof.has(GearProof.BLORVA) || !rankProof.has(GearProof.RADIANT)) {
            Ui.text(rankCard, "Open your bank to check for Blorva and Radiant.");
        }
        if (!rankProof.has(GearProof.RADIANT)) {
            Ui.text(rankCard, "Radiant in your costume room? Take a piece out so it can be found.");
        }
        if (isRankProofMissing()) {
            boolean nothingSaved = Json.object(linkedState, SITE_COPY).size() == 0;
            notice(rankCard, nothingSaved ? "The website doesn't have this data yet."
                : "The website doesn't have your latest data yet.");
            RankProof shown = rankProof;
            Ui.button(Ui.buttonRow(rankCard), "Update Website",
                () -> actions.send("/api/plugin/rank-proof", shown.toJson()));
        } else if (siteKeepsRankProof() && !rankProof.isEmpty()) {
            Ui.text(rankCard, "The website has all of this.");
        }
    }

    private String seen(GearProof proof) {
        return rankProof.has(proof) ? "Found" : "Not Seen";
    }
}
