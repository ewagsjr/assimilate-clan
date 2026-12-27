package gg.assimilate;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.inject.Provides;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.util.Collection;
import java.util.function.Consumer;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.MenuAction;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.events.StatChanged;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.client.Notifier;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.NpcLootReceived;
import net.runelite.client.events.OverlayMenuClicked;
import net.runelite.client.events.ServerNpcLoot;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStack;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.loottracker.LootReceived;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.DrawManager;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayMenuEntry;
import net.runelite.client.util.ImageUtil;
import okhttp3.OkHttpClient;

/** Connects RuneLite's events to the parts of the plugin and tracks who is logged in. */
@PluginDescriptor(
    internalName = "assimilate-clan",
    name = "Assimilate Clan",
    description = "Events, LFG groups, event drops and opt-in sharing for members of the Assimilate clan",
    tags = {"clan", "events", "lfg"}
)
public class AssimilatePlugin extends Plugin {
    @Inject
    private Client client;
    @Inject
    private ClientThread clientThread;
    @Inject
    private AssimilateConfig config;
    @Inject
    private ConfigManager configManager;
    @Inject
    private ClientToolbar toolbar;
    @Inject
    private ItemManager items;
    @Inject
    private DrawManager drawManager;
    @Inject
    private ChatMessageManager chat;
    @Inject
    private OkHttpClient http;
    @Inject
    private Gson gson;
    @Inject
    private Notifier notifier;
    @Inject
    private EventBus eventBus;

    private final GameSession session = new GameSession();
    private ClanPanel panel;
    private NavigationButton navigation;
    private ClanSync sync;
    private ActivityReporter reporter;
    private EventDropReporter eventDrops;
    private RankProofReporter rankProof;
    private SharingControls sharing;
    private CollectionLogImporter collectionLog;

    @Provides
    AssimilateConfig provideConfig(ConfigManager manager) {
        return manager.getConfig(AssimilateConfig.class);
    }

    @Override
    protected void startUp() {
        panel = new ClanPanel(new PanelActions(), config);
        panel.showWaitingForLogin();
        sync = new ClanSync(session, config, panel, http, gson, notifier,
            () -> getPluginDirectory().join("device.json"));
        reporter = new ActivityReporter(session, config, items, sync);
        eventDrops = new EventDropReporter(clientThread, chat, drawManager, items, config, session, sync);
        rankProof = new RankProofReporter(client, config, session, new GearMemory(configManager), sync::currentLink,
            proof -> SwingUtilities.invokeLater(() -> panel.showRankProof(proof)),
            slots -> SwingUtilities.invokeLater(() -> panel.showUnlockedSlots(slots)), sync::submitRankProof);
        sharing = new SharingControls(client, configManager, config, this::openSettings);
        collectionLog = new CollectionLogImporter(client, clientThread, items, config, session, sync);
        navigation = NavigationButton.builder()
            .tooltip("Assimilate Clan")
            .icon(ImageUtil.loadImageResource(AssimilatePlugin.class, "icon.png"))
            .panel(panel)
            .build();
        toolbar.addNavigation(navigation);
        clientThread.invoke(() -> {
            session.setLoggedIn(client.getGameState() == GameState.LOGGED_IN);
            updateCharacter();
            updateLauncherCharacter();
        });
        sync.start();
    }

    @Override
    protected void shutDown() {
        session.startNewEpoch();
        session.setLoggedIn(false);
        session.setCharacter("");
        session.setLauncherCharacter("");
        sync.stop();
        clientThread.invokeLater(collectionLog::stop);
        clientThread.invokeLater(eventDrops::stop);
        clientThread.invokeLater(rankProof::reset);
        toolbar.removeNavigation(navigation);
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event) {
        if (event.getGameState() != GameState.LOGGED_IN) {
            rankProof.settleAgain();
        }
        if (GameSession.staysLoggedIn(session.isLoggedIn(), event.getGameState())) {
            collectionLog.cancelReading();
            return;
        }
        boolean wasLoggedIn = session.isLoggedIn();
        boolean loggedIn = event.getGameState() == GameState.LOGGED_IN;
        session.setLoggedIn(loggedIn);
        if (loggedIn != wasLoggedIn) {
            dropPendingWork();
        }
        if (loggedIn && !wasLoggedIn) {
            showIfCurrent(panel::showLoading);
        }
        updateCharacter();
        updateLauncherCharacter();
        if (!loggedIn) {
            collectionLog.cancelReading();
            reporter.reset();
            rankProof.reset();
            showIfCurrent(panel::showWaitingForLogin);
        }
    }

    @Subscribe
    public void onClientTick(ClientTick event) {
        if (!session.isLoggedIn()) {
            updateLauncherCharacter();
        }
    }

    @Subscribe
    public void onGameTick(GameTick event) {
        updateCharacter();
        collectionLog.onGameTick();
        eventDrops.onGameTick();
        rankProof.onGameTick();
    }

    @Subscribe
    public void onItemContainerChanged(ItemContainerChanged event) {
        rankProof.onItemContainerChanged(event);
    }

    @Subscribe
    public void onConfigChanged(ConfigChanged event) {
        if (!event.getGroup().equals(AssimilateConfig.GROUP) || GearMemory.isMemoryKey(event.getKey())) {
            return;
        }
        dropPendingWork();
        SwingUtilities.invokeLater(panel::configChanged);
        sharing.onConfigChanged(event);
        if (event.getKey().equals(AssimilateConfig.SITE_URL_KEY)) {
            SwingUtilities.invokeLater(() -> {
                if (session.isLoggedIn()) {
                    panel.showNotLinked("Link RuneLite For This Site");
                } else {
                    panel.showWaitingForLogin();
                }
            });
        }
    }

    @Subscribe
    public void onChatMessage(ChatMessage event) {
        reporter.onChatMessage(event);
    }

    @Subscribe
    public void onStatChanged(StatChanged event) {
        reporter.onStatChanged(event);
    }

    @Subscribe
    public void onNpcLootReceived(NpcLootReceived event) {
        onLoot(event.getNpc().getName(), event.getItems());
    }

    @Subscribe
    public void onServerNpcLoot(ServerNpcLoot event) {
        onLoot(event.getComposition().getName(), event.getItems());
    }

    @Subscribe
    public void onLootReceived(LootReceived event) {
        // NPC loot arrives through the two events above, even when Loot Tracker is off.
        String type = event.getType().name();
        if (type.equals("PLAYER")) {
            onLoot("", event.getItems()); // the name would identify another player
        } else if (!type.equals("NPC")) {
            onLoot(event.getName(), event.getItems());
        }
    }

    @Subscribe
    public void onScriptPreFired(ScriptPreFired event) {
        collectionLog.onScriptPreFired(event);
    }

    @Subscribe
    public void onWidgetClosed(WidgetClosed event) {
        if (event.getGroupId() == InterfaceID.COLLECTION) {
            collectionLog.onLogClosed();
        }
    }

    private void onLoot(String source, Collection<ItemStack> stacks) {
        reporter.onLoot(source, stacks);
        eventDrops.onLoot(source, stacks);
    }

    private void updateCharacter() {
        boolean loggedIn = session.isLoggedIn();
        session.setWorld(loggedIn ? client.getWorld() : 0);
        String previous = session.character();
        String current = loggedIn ? GameText.playerName(client) : "";
        if (loggedIn && current.isEmpty()) {
            return; // the player is briefly missing after a load or hop
        }
        session.setCharacter(current);
        if (previous.equalsIgnoreCase(current)) {
            return;
        }
        if (!previous.isEmpty()) {
            dropPendingWork();
            SwingUtilities.invokeLater(panel::cancelLinking);
        }
        if (!current.isEmpty()) {
            sync.checkNow();
        }
    }

    /** The launcher supplies a character name, never the login name or email address. */
    private void updateLauncherCharacter() {
        boolean onLoginScreen = client.getGameState() == GameState.LOGIN_SCREEN;
        String selected = onLoginScreen ? GameText.normalSpaces(client.getLauncherDisplayName()).trim() : "";
        if (selected.equalsIgnoreCase(session.launcherCharacter())) {
            return;
        }
        session.setLauncherCharacter(selected);
        if (!session.isLoggedIn()) {
            session.startNewEpoch();
            showIfCurrent(panel::showWaitingForLogin);
        }
    }

    /** Unsent reports and running requests belong to the previous character or settings. */
    private void dropPendingWork() {
        session.startNewEpoch();
        sync.clearReports();
    }

    private void showIfCurrent(Runnable update) {
        int epoch = session.epoch();
        SwingUtilities.invokeLater(() -> {
            if (session.isCurrent(epoch)) {
                update.run();
            }
        });
    }

    /** RuneLite has no direct call for this, so it uses the event behind an overlay's Configure option. */
    private void openSettings() {
        Overlay source = new Overlay(this) {
            @Override
            public Dimension render(Graphics2D graphics) {
                return null;
            }
        };
        OverlayMenuEntry configure =
            new OverlayMenuEntry(MenuAction.RUNELITE_OVERLAY_CONFIG, "Configure", getName());
        eventBus.post(new OverlayMenuClicked(configure, source));
    }

    private final class PanelActions implements ClanActions {
        @Override
        public void send(String path, JsonObject body) {
            sync.send(path, body);
        }

        @Override
        public void link(String code, Consumer<String> onResult) {
            sync.linkCharacter(code, onResult);
        }

        @Override
        public void unlink() {
            sync.unlink();
        }

        @Override
        public void refreshGroups() {
            sync.refreshGroups();
        }

        @Override
        public void refreshDrops() {
            sync.refreshDrops();
        }

        @Override
        public void previewCollectionLog() {
            clientThread.invokeLater(collectionLog::start);
        }

        @Override
        public void openSettings() {
            AssimilatePlugin.this.openSettings();
        }

        @Override
        public void turnOffSharing() {
            sharing.turnOffAll();
        }

        @Override
        public void panelOpened() {
            sync.checkNow();
        }
    }
}
