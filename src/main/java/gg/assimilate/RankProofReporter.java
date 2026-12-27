package gg.assimilate;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.WorldType;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.client.config.RuneScapeProfileType;

/**
 * Reads the member's own rank proof while they play and shows it in the panel. Submits it only if they turned
 * that on. Runs on the client thread.
 */
final class RankProofReporter {
    /** Progress and items arrive over the first moments of a login or world hop. */
    private static final int SETTLE_TICKS = 3;
    /**
     * The member's own items. Other players' gear and trades use other containers. Costume rooms are left out,
     * because visitors can view them and the game doesn't say whose house it is.
     */
    private static final Set<Integer> OWN_CONTAINERS = Set.of(InventoryID.INV, InventoryID.WORN, InventoryID.BANK);

    private final Client client;
    private final AssimilateConfig config;
    private final GameSession session;
    private final GearMemory memory;
    private final Supplier<ClanLink> currentLink;
    private final Consumer<RankProof> show;
    private final IntConsumer showSlots;
    private final BiConsumer<ClanLink, RankProof> submit;
    private final Set<Integer> changedContainers = new HashSet<>();
    private final Set<GearProof> gear = EnumSet.noneOf(GearProof.class);
    private String character = "";
    private CombatProgress combat;
    private RankProof known; // null until something has been read
    private RankProof submitted;
    private ClanLink submittedLink = ClanLink.NONE;
    private int unlockedSlots;
    private int readyTicks;

    /** {@code show} gets null, and {@code showSlots} gets 0, when there is no character to show. */
    RankProofReporter(Client client, AssimilateConfig config, GameSession session, GearMemory memory,
                      Supplier<ClanLink> currentLink, Consumer<RankProof> show, IntConsumer showSlots,
                      BiConsumer<ClanLink, RankProof> submit) {
        this.client = client;
        this.config = config;
        this.session = session;
        this.memory = memory;
        this.currentLink = currentLink;
        this.show = show;
        this.showSlots = showSlots;
        this.submit = submit;
    }

    /** Forgets everything read so far, so nothing carries over to another character. */
    void reset() {
        startReading("");
        changedContainers.clear();
    }

    /** Waits for the game to finish loading again. */
    void settleAgain() {
        readyTicks = 0;
    }

    void onItemContainerChanged(ItemContainerChanged event) {
        if (OWN_CONTAINERS.contains(event.getContainerId()) && isStandardWorld()) {
            changedContainers.add(event.getContainerId());
        }
    }

    void onGameTick() {
        if (!isStandardWorld()) {
            reset();
            return;
        }
        boolean playing = session.isLoggedIn() && client.getGameState() == GameState.LOGGED_IN;
        String current = playing ? GameText.playerName(client) : "";
        if (current.isEmpty()) {
            settleAgain();
            return;
        }
        if (!character.equals(current)) {
            startReading(current);
        }
        if (readyTicks < SETTLE_TICKS) {
            readyTicks++;
            if (readyTicks < SETTLE_TICKS) {
                return;
            }
            for (GearProof proof : GearProof.values()) {
                if (memory.hasSeen(proof)) {
                    gear.add(proof);
                }
            }
            // These may have loaded before the plugin started. The bank is only read after it is opened.
            changedContainers.add(InventoryID.INV);
            changedContainers.add(InventoryID.WORN);
        }
        read();
        submitIfAllowed();
    }

    private void startReading(String newCharacter) {
        character = newCharacter;
        combat = null;
        gear.clear();
        submitted = null;
        if (known != null) {
            known = null;
            show.accept(null);
        }
        updateSlots(0);
        settleAgain();
    }

    private void read() {
        updateSlots(client.getVarpValue(VarPlayerID.COLLECTION_COUNT));
        CombatProgress progress = CombatProgress.read(client);
        if (progress != null) {
            combat = progress;
        }
        for (int container : changedContainers) {
            findGear(client.getItemContainer(container));
        }
        changedContainers.clear();
        RankProof proof = new RankProof(combat, gear);
        if (!proof.equals(known)) {
            known = proof;
            show.accept(proof);
        }
    }

    private void submitIfAllowed() {
        ClanLink link = currentLink.get();
        if (!SharingOption.RANK_PROOF.enabled(config) || !link.isLinked()
            || !link.isFor(config.siteUrl().trim(), character)) {
            submitted = null;
        } else if (!known.isEmpty() && (link != submittedLink || !known.equals(submitted))) {
            submitted = known;
            submittedLink = link;
            submit.accept(link, known);
        }
    }

    /** The game's own count of unlocked collection log slots. Only compared with the site's, never sent. */
    private void updateSlots(int count) {
        if (count != unlockedSlots) {
            unlockedSlots = count;
            showSlots.accept(count);
        }
    }

    private void findGear(ItemContainer container) {
        if (container == null) {
            return;
        }
        for (Item item : container.getItems()) {
            for (GearProof proof : GearProof.values()) {
                if (item.getQuantity() > 0 && proof.includes(item.getId()) && gear.add(proof)) {
                    memory.remember(proof);
                }
            }
        }
    }

    /** Other game modes have their own progress and items. RuneLite counts tournament worlds as standard. */
    private boolean isStandardWorld() {
        return RuneScapeProfileType.getCurrent(client) == RuneScapeProfileType.STANDARD
            && !client.getWorldType().contains(WorldType.TOURNAMENT_WORLD);
    }
}
