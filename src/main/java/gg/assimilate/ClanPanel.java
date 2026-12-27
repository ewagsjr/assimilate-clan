package gg.assimilate;

import com.google.gson.JsonObject;
import java.awt.BorderLayout;
import java.util.List;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;

/** The sidebar panel. Decides which state every tab shows; the tabs draw their own content. */
final class ClanPanel extends PluginPanel {
    static final String NOT_LINKED = "Account not linked";

    private final ClanActions actions;
    private final AssimilateConfig config;
    private final JLabel status = Ui.smallLabel("");
    private final JTabbedPane tabs = new JTabbedPane();
    private final HostAlerts alerts;
    private final EventsTab events;
    private final GroupsTab groups;
    private final DropsTab drops;
    private final AccountTab account;
    private final List<JPanel> tabViews;
    private LinkForm linkForm;
    private JsonObject linkedState;
    private volatile boolean open;

    ClanPanel(ClanActions actions, AssimilateConfig config) {
        this.actions = actions;
        this.config = config;
        EventControls controls = new EventControls(this, actions);
        alerts = new HostAlerts(controls);
        events = new EventsTab(this, actions, controls);
        groups = new GroupsTab(actions);
        drops = new DropsTab(actions, config);
        account = new AccountTab(this, actions, config);
        tabViews = List.of(events.view, groups.view, drops.view, account.view);

        setLayout(new BorderLayout(0, 6));
        setBorder(new EmptyBorder(8, 6, 8, 6));
        JPanel header = Ui.column();
        Ui.heading(header, "Assimilate Clan");
        Ui.addRow(header, status);
        Ui.addRow(header, alerts.view);
        add(header, BorderLayout.NORTH);

        tabs.setFont(FontManager.getRunescapeSmallFont());
        tabs.addTab("Events", events.view);
        tabs.addTab("LFG", groups.view);
        tabs.addTab("Drops", drops.view);
        tabs.addTab("Me", account.view);
        add(tabs, BorderLayout.CENTER);
        showNotLinked(NOT_LINKED);
    }

    @Override
    public void onActivate() {
        open = true;
        actions.panelOpened();
    }

    @Override
    public void onDeactivate() {
        open = false;
    }

    /** Safe to call from any thread. */
    boolean isOpen() {
        return open;
    }

    void showStatus(String message) {
        status.setText(message);
    }

    void showGroupsStatus(String message) {
        groups.finishRefresh(message);
    }

    void showDropsStatus(String message) {
        drops.finishRefresh(message);
    }

    void showWaitingForLogin() {
        reset("Waiting for login");
        showInEveryTab("Log in to RuneScape", "Your clan panel will load when your character is available.");
        finish();
    }

    void showLoading() {
        reset("Loading your account…");
        showInEveryTab("Loading", "Checking this character's clan link.");
        finish();
    }

    void showNotLinked(String message) {
        reset(message);
        showInEveryTab("Link your account",
            "On the clan site, go to Settings → RuneLite and click Get Link Code.");
        for (JPanel view : tabViews) {
            Ui.button(Ui.buttonRow(view), "Use Link Code", this::openLinkForm);
        }
        finish();
    }

    void showLinked(JsonObject state) {
        closeLinkForm();
        clearTabs();
        linkedState = state;
        JsonObject profile = Json.object(state, "me");
        showStatus(Json.string(profile, "rsn") + " · " + AccountTab.rank(profile));
        updateAlerts();
        events.show(state);
        groups.show(state);
        drops.show(state);
        account.show(state);
        updateAccountTitle();
        finish();
    }

    /** Null when no character is being played. */
    void showRankProof(RankProof proof) {
        account.showRankProof(proof);
        updateAccountTitle();
    }

    /** Zero when no character is being played. */
    void showUnlockedSlots(int count) {
        account.showUnlockedSlots(count);
        updateAccountTitle();
    }

    /** Marks the tab, so members notice from any other tab. */
    private void updateAccountTitle() {
        tabs.setTitleAt(tabs.indexOfComponent(account.view), account.isSiteMissingData() ? "Me (!)" : "Me");
    }

    /** A linked character picked in the Jagex Launcher, before login: visible, but nothing can be clicked. */
    void showLoginPreview(JsonObject state) {
        showLinked(state);
        alerts.clear();
        showStatus(Json.string(Json.object(state, "me"), "rsn") + " · Log in to interact");
        tabViews.forEach(Ui::disableButtons);
    }

    void configChanged() {
        account.updateSharing();
        drops.updateSharing();
        if (linkedState != null) {
            updateAlerts();
        }
    }

    void cancelLinking() {
        if (linkForm != null) {
            showNotLinked(NOT_LINKED);
        }
    }

    private void openLinkForm() {
        if (linkedState != null) {
            return;
        }
        tabs.setSelectedComponent(account.view);
        if (linkForm == null) {
            account.clear();
            linkForm = new LinkForm(account.view, actions, this::showStatus, this::cancelLinking);
            Ui.addFiller(account.view);
            Ui.refresh(account.view);
        }
        linkForm.focus();
    }

    private void closeLinkForm() {
        if (linkForm != null) {
            linkForm.close();
            linkForm = null;
        }
    }

    private void updateAlerts() {
        if (SharingOption.HOST_ALERTS.enabled(config)) {
            alerts.show(linkedState);
        } else {
            alerts.clear();
        }
    }

    private void reset(String message) {
        closeLinkForm();
        clearTabs();
        linkedState = null;
        alerts.clear();
        groups.finishRefresh("");
        drops.finishRefresh("");
        showStatus(message);
    }

    private void clearTabs() {
        events.view.removeAll();
        groups.view.removeAll();
        drops.view.removeAll();
        account.clear();
        updateAccountTitle();
    }

    private void showInEveryTab(String title, String detail) {
        for (JPanel view : tabViews) {
            Ui.emptyState(view, title, detail);
        }
    }

    private void finish() {
        tabViews.forEach(Ui::addFiller);
        Ui.refresh(this);
    }
}
