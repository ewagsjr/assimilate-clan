package gg.assimilate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.WorldType;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import org.junit.Before;
import org.junit.Test;

public class RankProofReporterTest {
    private static final String SITE = "https://assimilate.gg";
    private static final String RADIANT = "{\"radiant\":true}";
    private static final int SETTLED = 3;

    private final FakeGame game = new FakeGame();
    private final GameSession session = new GameSession();
    private final List<String> submitted = new ArrayList<>();
    private final Set<String> remembered = new HashSet<>();
    private RankProof shown;
    private int shownSlots;
    private boolean optedIn = true;
    private ClanLink link = new ClanLink(SITE, "Spec Iron", "iron-token");
    private RankProofReporter reporter;

    @Before
    public void setUp() {
        AssimilateConfig config = new AssimilateConfig() {
            @Override
            public boolean rankProof() {
                return optedIn;
            }
        };
        session.setLoggedIn(true);
        GearMemory memory = new GearMemory(null) {
            @Override
            boolean hasSeen(GearProof proof) {
                return remembered.contains(game.character + " " + proof.key);
            }

            @Override
            void remember(GearProof proof) {
                remembered.add(game.character + " " + proof.key);
            }
        };
        reporter = new RankProofReporter(game.client, config, session, memory, () -> link, proof -> shown = proof,
            slots -> shownSlots = slots, (owner, proof) -> submitted.add(owner.character + " " + proof.toJson()));
    }

    @Test
    public void collectionLogCountIsShownButNeverSent() {
        game.varps.put(VarPlayerID.COLLECTION_COUNT, 812);
        tick(10);
        assertEquals(812, shownSlots);
        assertTrue(submitted.isEmpty());
        reporter.reset();
        assertEquals(0, shownSlots);
    }

    @Test
    public void gearSeenBeforeOptingInIsKeptButNotSent() {
        optedIn = false;
        change(InventoryID.BANK, item(ItemID.PURIFYING_SIGIL));
        tick(10);
        assertTrue(submitted.isEmpty());
        assertTrue(shown.has(GearProof.RADIANT));

        // Days later, with the bank closed.
        reporter.reset();
        assertNull(shown);
        game.containers.clear();
        tick(10);
        assertTrue(submitted.isEmpty());
        assertTrue(shown.has(GearProof.RADIANT));
        optedIn = true;
        tick(10);
        assertEquals(List.of("Spec Iron " + RADIANT), submitted);
    }

    @Test
    public void unlinkedCharactersAreRememberedForLater() {
        ClanLink later = link;
        link = ClanLink.NONE;
        change(InventoryID.WORN, item(ItemID.TORVA_HELM_SANGUINE));
        tick(10);
        assertTrue(submitted.isEmpty());
        link = later;
        tick(10);
        assertEquals(List.of("Spec Iron {\"blorva\":true}"), submitted);
    }

    @Test
    public void combatProgressIsSentOnceAndAgainWhenItChanges() {
        game.loadThresholds();
        game.varbits.put(VarbitID.CA_POINTS, 1_100);
        tick(SETTLED - 1);
        assertTrue("Still loading", submitted.isEmpty());
        tick(50);
        assertEquals(1, submitted.size());
        assertTrue(submitted.get(0).startsWith("Spec Iron {\"combat\":{\"tier\":\"elite\""));

        game.varbits.put(VarbitID.CA_POINTS, 1_106); // more points, same tier
        tick(10);
        assertEquals(1, submitted.size());
        game.completeTask(VarPlayerID.CA_TASK_COMPLETED_15, 19);
        tick(10);
        assertEquals(2, submitted.size());
        assertTrue(submitted.get(1).endsWith("\"whisperer\":true}}}"));
    }

    @Test
    public void anyFinishedPieceInAnyOwnContainerIsProof() {
        int[] containers = {InventoryID.INV, InventoryID.WORN, InventoryID.BANK};
        int[] radiant = {ItemID.RADIANT_OATHPLATE_HELM, ItemID.RADIANT_OATHPLATE_CHEST,
            ItemID.RADIANT_OATHPLATE_LEGS, ItemID.PURIFYING_SIGIL};
        int[] blorva = {ItemID.TORVA_HELM_SANGUINE, ItemID.TORVA_CHEST_SANGUINE,
            ItemID.TORVA_LEGS_SANGUINE, ItemID.DT2_SANGUINE_TORVA_KIT};
        for (int container : containers) {
            for (int item : radiant) {
                assertProves(container, item, RADIANT);
            }
            for (int item : blorva) {
                assertProves(container, item, "{\"blorva\":true}");
            }
        }
    }

    @Test
    public void blorvaAndRadiantAreSeparateProofs() {
        change(InventoryID.WORN, item(ItemID.TORVA_CHEST_SANGUINE));
        tick(10);
        change(InventoryID.BANK, item(ItemID.PURIFYING_SIGIL));
        tick(10);
        change(InventoryID.WORN);
        tick(10);
        assertEquals(List.of("Spec Iron {\"blorva\":true}", "Spec Iron {\"radiant\":true,\"blorva\":true}"), submitted);
    }

    @Test
    public void regularTorvaAndBlorvaPlaceholdersAreNotProof() {
        change(InventoryID.BANK,
            item(ItemID.TORVA_HELM), item(ItemID.TORVA_CHEST), item(ItemID.TORVA_LEGS),
            item(ItemID.BROKEN_TORVA_HELM), item(ItemID.BROKEN_TORVA_CHEST), item(ItemID.BROKEN_TORVA_LEGS),
            item(ItemID.TORVA_HELM_LEGACY), item(ItemID.TORVA_CHEST_LEGACY), item(ItemID.TORVA_LEGS_LEGACY),
            item(ItemID.SET_TORVA_ARMOUR),
            new Item(ItemID.Placeholder.TORVA_HELM_SANGUINE, 0), new Item(ItemID.Placeholder.TORVA_CHEST_SANGUINE, 0),
            new Item(ItemID.Placeholder.TORVA_LEGS_SANGUINE, 1),
            new Item(ItemID.Placeholder.DT2_SANGUINE_TORVA_KIT, 0),
            new Item(ItemID.DT2_SANGUINE_TORVA_KIT, 0));
        tick(10);
        assertTrue(submitted.isEmpty());
    }

    @Test
    public void partsPlaceholdersAndPlainOathplateAreNotProof() {
        change(InventoryID.BANK,
            item(ItemID.PURIFYING_SIGIL_LEFT), item(ItemID.PURIFYING_SIGIL_RIGHT), item(ItemID.PURIFYING_SIGIL_MIDDLE),
            item(ItemID.PURIFYING_SIGIL_TOP), item(ItemID.PURIFYING_SIGIL_BOTTOM),
            item(ItemID.OATHPLATE_HELM), item(ItemID.OATHPLATE_CHEST), item(ItemID.OATHPLATE_LEGS),
            new Item(ItemID.Placeholder.PURIFYING_SIGIL, 0), new Item(ItemID.Placeholder.RADIANT_OATHPLATE_HELM, 0),
            new Item(ItemID.Placeholder.RADIANT_OATHPLATE_CHEST, 0),
            new Item(ItemID.Placeholder.RADIANT_OATHPLATE_LEGS, 1),
            new Item(ItemID.PURIFYING_SIGIL, 0));
        tick(10);
        assertTrue(submitted.isEmpty());
    }

    @Test
    public void otherPlayersItemsAreIgnored() {
        int tradePartner = InventoryID.TRADEOFFER | 0x8000;
        change(tradePartner, item(ItemID.RADIANT_OATHPLATE_CHEST));
        tick(10);
        assertTrue(submitted.isEmpty());
    }

    @Test
    public void radiantStaysKnownAfterItIsPutAway() {
        change(InventoryID.INV, item(ItemID.PURIFYING_SIGIL));
        tick(10);
        change(InventoryID.INV);
        tick(10);
        assertEquals(List.of("Spec Iron " + RADIANT), submitted);
    }

    @Test
    public void costumeRoomsOnlyCountOnceAPieceIsTakenOut() {
        // Visitors can look, but only the owner can take something out.
        change(InventoryID.POH_COSTUMES, item(ItemID.RADIANT_OATHPLATE_HELM));
        change(InventoryID.POH_COSTUMES | 0x8000, item(ItemID.RADIANT_OATHPLATE_HELM));
        tick(10);
        assertTrue(submitted.isEmpty());
        assertTrue(remembered.isEmpty());
        change(InventoryID.INV, item(ItemID.RADIANT_OATHPLATE_HELM));
        tick(10);
        assertEquals(List.of("Spec Iron " + RADIANT), submitted);
    }

    @Test
    public void unknownPartsAreLeftOut() {
        change(InventoryID.WORN, item(ItemID.RADIANT_OATHPLATE_LEGS));
        tick(10);
        assertEquals(List.of("Spec Iron " + RADIANT), submitted);

        submitted.clear();
        reporter.reset();
        remembered.clear();
        game.containers.clear();
        game.loadThresholds();
        tick(10);
        assertEquals(1, submitted.size());
        assertTrue(submitted.get(0).contains("\"tier\":\"none\""));
        assertTrue("A closed bank proves nothing", !submitted.get(0).contains("radiant"));
    }

    @Test
    public void onlyTheLinkedCharacterIsRead() {
        game.loadThresholds();
        game.character = "Spec Main";
        change(InventoryID.INV, item(ItemID.PURIFYING_SIGIL));
        tick(10);
        link = ClanLink.NONE;
        tick(10);
        link = new ClanLink("https://other.example", "Spec Main", "main-token");
        tick(10);
        assertTrue(submitted.isEmpty());
    }

    @Test
    public void nothingCarriesOverToAnotherCharacter() {
        change(InventoryID.BANK, item(ItemID.PURIFYING_SIGIL), item(ItemID.DT2_SANGUINE_TORVA_KIT));
        tick(10);
        assertEquals(1, submitted.size());
        submitted.clear();

        reporter.reset(); // logging out
        game.containers.clear();
        game.character = "Spec Main";
        link = new ClanLink(SITE, "Spec Main", "main-token");
        tick(10);
        assertTrue(submitted.isEmpty());
        game.loadThresholds();
        tick(10);
        assertEquals(1, submitted.size());
        assertTrue(submitted.get(0).startsWith("Spec Main {\"combat\""));
        assertTrue(!submitted.get(0).contains("radiant"));
        assertTrue(!submitted.get(0).contains("blorva"));
    }

    @Test
    public void otherGameModesAreIgnored() {
        for (WorldType mode : List.of(WorldType.SEASONAL, WorldType.DEADMAN, WorldType.PVP_ARENA,
            WorldType.BETA_WORLD, WorldType.QUEST_SPEEDRUNNING, WorldType.TOURNAMENT_WORLD)) {
            game.worldTypes.add(mode);
            game.loadThresholds();
            change(InventoryID.BANK, item(ItemID.PURIFYING_SIGIL));
            tick(10);
            assertTrue(mode.name(), submitted.isEmpty());
            game.worldTypes.remove(mode);
        }
        // Back on a standard world, that bank must not count.
        game.varbits.clear();
        tick(10);
        assertTrue(submitted.isEmpty());
    }

    @Test
    public void nothingIsReadWhileTheGameLoads() {
        game.loadThresholds();
        game.state = GameState.LOADING;
        tick(10);
        assertTrue(submitted.isEmpty());
        game.state = GameState.LOGGED_IN;
        tick(SETTLED - 1);
        reporter.settleAgain(); // a hop
        tick(SETTLED - 1);
        assertTrue(submitted.isEmpty());
        tick(1);
        assertEquals(1, submitted.size());
    }

    private void assertProves(int container, int item, String proof) {
        submitted.clear();
        reporter.reset();
        remembered.clear();
        change(container, item(ItemID.COINS), item(item));
        tick(10);
        assertEquals(List.of("Spec Iron " + proof), submitted);
        game.containers.clear();
    }

    private void change(int container, Item... items) {
        game.containers.put(container, game.container(container, items));
        reporter.onItemContainerChanged(new ItemContainerChanged(container, game.containers.get(container)));
    }

    private void tick(int times) {
        for (int i = 0; i < times; i++) {
            reporter.onGameTick();
        }
    }

    private static Item item(int id) {
        return new Item(id, 1);
    }
}
