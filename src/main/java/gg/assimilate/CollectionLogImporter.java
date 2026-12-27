package gg.assimilate;

import com.google.gson.JsonObject;
import java.awt.Component;
import java.util.Set;
import javax.swing.SwingUtilities;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.MenuAction;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.RuneScapeProfileType;
import net.runelite.client.game.ItemManager;

/**
 * Reads the member's own collection log when they ask, shows them the list, and uploads it only if they agree.
 * Runs on the client thread, except for the dialog and the upload.
 */
final class CollectionLogImporter {
    private static final int TIMEOUT_TICKS = 12;
    /** Slots arrive over several ticks, so wait for a pause before trusting the count. */
    private static final int SETTLE_TICKS = 3;

    private final Client client;
    private final ClientThread clientThread;
    private final ItemManager items;
    private final AssimilateConfig config;
    private final GameSession session;
    private final ClanSync sync;
    private Set<Integer> catalog;
    private Capture reading;
    private Capture confirming; // from the dialog opening until the upload ends

    CollectionLogImporter(Client client, ClientThread clientThread, ItemManager items, AssimilateConfig config,
                          GameSession session, ClanSync sync) {
        this.client = client;
        this.clientThread = clientThread;
        this.items = items;
        this.config = config;
        this.session = session;
        this.sync = sync;
    }

    /** Runs only when the member clicks Preview Collection Log. Opens Search once; never queued or retried. */
    void start() {
        Widget log = ownLog();
        Widget searchToggle = client.getWidget(InterfaceID.Collection.SEARCH_TOGGLE);
        ClanLink link = sync.currentLink();
        if (log == null || searchToggle == null || searchToggle.isHidden()) {
            tell("Open your own Collection Log to start a preview.");
        } else if (reading != null || confirming != null) {
            tell("A Showcase import is already in progress.");
        } else if (!link.isLinked() || !link.isFor(config.siteUrl().trim(), GameText.playerName(client))) {
            tell("Link your current character in the Assimilate sidebar first.");
        } else if (isSearchOpen()) {
            tell("Click Back in the Collection Log, then start Preview Collection Log again.");
        } else {
            read(log, link);
        }
    }

    /** Stops an unfinished read. A list already shown to the member checks the session itself. */
    void cancelReading() {
        reading = null;
    }

    void stop() {
        reading = null;
        confirming = null;
    }

    void onScriptPreFired(ScriptPreFired event) {
        if (event.getScriptId() == CollectionLogImport.SLOT_SCRIPT && event.getScriptEvent() != null
            && reading != null && isUnchanged(reading)) {
            reading.slots.record(event.getScriptEvent().getArguments());
            reading.lastSlotTick = client.getTickCount();
        }
    }

    void onLogClosed() {
        reading = null;
        if (confirming != null) {
            confirming.logClosed = true;
        }
    }

    void onGameTick() {
        Capture capture = reading;
        if (capture == null) {
            return;
        }
        int tick = client.getTickCount();
        if (!isUnchanged(capture)) {
            reading = null;
            tell("Collection log changed. Nothing sent.");
        } else if (tick >= capture.deadline) {
            reading = null;
            tell(capture.slots.incompleteMessage());
        } else if (capture.slots.isReadable() && tick - capture.lastSlotTick >= SETTLE_TICKS) {
            reading = null;
            confirm(capture);
        }
    }

    private void read(Widget log, ClanLink link) {
        try {
            if (catalog == null) {
                catalog = CollectionLogImport.catalog(client);
            }
            int expected = client.getVarpValue(VarPlayerID.COLLECTION_COUNT);
            reading = new Capture(link, log, expected, new CollectionLogImport(expected, catalog));
        } catch (RuntimeException e) {
            tell("No importable slots loaded.");
            return;
        }
        // Reading starts before Search opens, so slots sent by opening the log itself are not mixed in.
        client.menuAction(-1, InterfaceID.Collection.SEARCH_TOGGLE, MenuAction.CC_OP, 1, -1, "Search", null);
    }

    private void confirm(Capture capture) {
        JsonObject log;
        try {
            log = capture.slots.toJson(id -> items.getItemComposition(id).getMembersName());
        } catch (IllegalStateException e) {
            tell("Couldn't read every slot. Nothing sent.");
            return;
        }
        Component canvas = client.getCanvas();
        confirming = capture;
        SwingUtilities.invokeLater(() -> {
            boolean confirmed = false;
            try {
                confirmed = askMember(canvas, capture, log);
            } finally {
                boolean save = confirmed;
                clientThread.invokeLater(() -> finish(capture, log, save));
            }
        });
    }

    private boolean askMember(Component canvas, Capture capture, JsonObject log) {
        if (!isSameSession(capture)) {
            return false;
        }
        if (capture.slots.countMismatch()) {
            Dialogs.showCollectionLogMismatch(canvas, capture.expected, log);
            return false;
        }
        return Dialogs.confirmCollectionLog(canvas, capture.link.character, capture.link.site, log);
    }

    private void finish(Capture capture, JsonObject log, boolean confirmed) {
        if (confirming != capture) {
            return;
        }
        boolean approved = capture.slots.complete()
            && capture.approval.decide(confirmed, session.epoch(), client.getWorld(), GameText.playerName(client))
            && isSameSession(capture)
            && isUnchanged(capture);
        if (!approved) {
            confirming = null;
            if (session.isLoggedIn()) {
                tell("Import canceled. Nothing sent.");
            }
        } else if (!sync.submit(() -> upload(capture, log))) {
            confirming = null;
        }
    }

    private void upload(Capture capture, JsonObject log) {
        String result = "Import canceled. Nothing sent.";
        try {
            if (isSameSession(capture)) {
                sync.client(capture.link).request("/api/plugin/collection-log", log);
                sync.reloadAccount();
                result = "Collection Log saved to your account.";
            }
        } catch (Exception e) {
            result = "The clan site did not confirm the import. Try again.";
        }
        String message = result;
        clientThread.invokeLater(() -> {
            if (confirming == capture) {
                confirming = null;
                if (isSameSession(capture)) {
                    tell(message);
                }
            }
        });
    }

    /** Safe to call from any thread. */
    private boolean isSameSession(Capture capture) {
        return !capture.logClosed && session.isLoggedIn() && isSameLink(capture)
            && capture.approval.matches(session.epoch(), session.world(), session.character());
    }

    /** Also checks the game itself, so it needs the client thread. */
    private boolean isUnchanged(Capture capture) {
        return isSameLink(capture)
            && capture.approval.matches(session.epoch(), client.getWorld(), GameText.playerName(client))
            && ownLog() == capture.log
            && client.getVarpValue(VarPlayerID.COLLECTION_COUNT) == capture.expected;
    }

    private boolean isSameLink(Capture capture) {
        return capture.link == sync.currentLink() && capture.link.site.equals(config.siteUrl().trim());
    }

    /** The open collection log, unless it is a house guest book or a game mode with its own progress. */
    private Widget ownLog() {
        if (client.getGameState() != GameState.LOGGED_IN || client.getLocalPlayer() == null
            || client.getVarbitValue(VarbitID.COLLECTION_POH_HOST_BOOK_OPEN) != 0
            || RuneScapeProfileType.getCurrent(client) != RuneScapeProfileType.STANDARD) {
            return null;
        }
        Widget log = client.getWidget(InterfaceID.Collection.UNIVERSE);
        return log != null && !log.isHidden() ? log : null;
    }

    private boolean isSearchOpen() {
        Widget search = client.getWidget(InterfaceID.Collection.CONTENT_SEARCH);
        return search != null && !search.isHidden();
    }

    private void tell(String message) {
        client.addChatMessage(ChatMessageType.CONSOLE, "Assimilate", message, null);
    }

    /** One read of the log, tied to the character, link and log it started from. */
    private final class Capture {
        final ClanLink link;
        final Widget log;
        final int expected;
        final int deadline = client.getTickCount() + TIMEOUT_TICKS;
        final CollectionLogImport slots;
        final CollectionLogImport.Approval approval;
        int lastSlotTick;
        volatile boolean logClosed;

        Capture(ClanLink link, Widget log, int expected, CollectionLogImport slots) {
            this.link = link;
            this.log = log;
            this.expected = expected;
            this.slots = slots;
            this.approval = new CollectionLogImport.Approval(session.epoch(), client.getWorld(), link.character);
        }
    }
}
