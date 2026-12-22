package gg.assimilate;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.IntFunction;
import net.runelite.api.Client;
import net.runelite.api.EnumComposition;
import net.runelite.api.gameval.ItemID;

/** The unlocked slots seen during one read of the collection log. */
final class CollectionLogImport {
    /** The game runs this script once per unlocked slot when the log's Search opens. It has no gameval name. */
    static final int SLOT_SCRIPT = 4100;

    // Where the game's cache lists the log's contents: tabs, then pages, then items. These have no gameval names.
    private static final int TABS_ENUM = 2102;
    private static final int TAB_PAGES_PARAM = 683;
    private static final int PAGE_ITEMS_PARAM = 690;
    private static final int REPLACED_ITEMS_ENUM = 3721;

    private static final int MAX_SLOTS = 2_000;
    private static final int MAX_ITEM_ID = 1_000_000;
    private static final int MAX_NAME_LENGTH = 80;

    /** Motherlode Mine and Volcanic Mine share these four slots, but Search sends both sets of IDs. */
    private static final Map<Integer, Integer> SHARED_SLOTS = Map.of(
        ItemID.FOSSIL_MOTHERLODE_REWARD_HAT, ItemID.MOTHERLODE_REWARD_HAT,
        ItemID.FOSSIL_MOTHERLODE_REWARD_TOP, ItemID.MOTHERLODE_REWARD_TOP,
        ItemID.FOSSIL_MOTHERLODE_REWARD_LEGS, ItemID.MOTHERLODE_REWARD_LEGS,
        ItemID.FOSSIL_MOTHERLODE_REWARD_BOOTS, ItemID.MOTHERLODE_REWARD_BOOTS);

    private final int expected;
    private final Set<Integer> catalog;
    private final Set<Integer> unlocked = new TreeSet<>();

    CollectionLogImport(int expected, Set<Integer> catalog) {
        if (expected < 1 || expected > MAX_SLOTS) {
            throw new IllegalArgumentException("No complete collection log is loaded.");
        }
        this.expected = expected;
        this.catalog = catalog;
    }

    /** Every item ID the current game version can show in the log. */
    static Set<Integer> catalog(Client client) {
        Set<Integer> ids = new HashSet<>();
        for (int tab : client.getEnum(TABS_ENUM).getIntVals()) {
            int pages = client.getStructComposition(tab).getIntValue(TAB_PAGES_PARAM);
            for (int page : client.getEnum(pages).getIntVals()) {
                int items = client.getStructComposition(page).getIntValue(PAGE_ITEMS_PARAM);
                for (int id : client.getEnum(items).getIntVals()) {
                    ids.add(id);
                }
            }
        }
        EnumComposition replacements = client.getEnum(REPLACED_ITEMS_ENUM);
        for (int retired : replacements.getKeys()) {
            ids.remove(retired);
        }
        for (int current : replacements.getIntVals()) {
            ids.add(current);
        }
        if (ids.isEmpty()) {
            throw new IllegalStateException("Collection log catalog is unavailable.");
        }
        return Set.copyOf(ids);
    }

    /** Takes the slot script's arguments: the script ID, the item ID and the quantity received. */
    void record(Object[] arguments) {
        if (arguments == null || arguments.length < 3
            || !(arguments[1] instanceof Integer) || !(arguments[2] instanceof Integer)) {
            return;
        }
        int id = (int) arguments[1];
        int quantity = (int) arguments[2];
        if (quantity > 0 && id > 0 && id <= MAX_ITEM_ID && catalog.contains(id) && unlocked.size() <= MAX_SLOTS) {
            unlocked.add(SHARED_SLOTS.getOrDefault(id, id));
        }
    }

    /** True once the slots match the game's own count. Only a complete log can be uploaded. */
    boolean complete() {
        return unlocked.size() == expected;
    }

    boolean countMismatch() {
        return unlocked.size() > expected && unlocked.size() <= MAX_SLOTS;
    }

    /** Enough was read to show the member, even if the count is wrong. */
    boolean isReadable() {
        return complete() || countMismatch();
    }

    String incompleteMessage() {
        return "Read " + unlocked.size() + " of " + expected + " slots. Nothing sent.";
    }

    /** The slots in the site's JSON format. */
    JsonObject toJson(IntFunction<String> nameOf) {
        if (!isReadable()) {
            throw new IllegalStateException("The full collection log did not load.");
        }
        JsonArray slots = new JsonArray();
        for (int id : unlocked) {
            String name = nameOf.apply(id);
            if (name == null || name.isBlank() || name.equals("null") || name.length() > MAX_NAME_LENGTH) {
                throw new IllegalStateException("A collection log item could not be read.");
            }
            JsonObject slot = new JsonObject();
            slot.addProperty("id", id);
            slot.addProperty("name", name);
            slots.add(slot);
        }
        JsonObject log = new JsonObject();
        log.add("slots", slots);
        return log;
    }

    /** Permission to upload, tied to the session that asked for it and good for one answer. */
    static final class Approval {
        private final int epoch;
        private final int world;
        private final String character;
        private boolean decided;

        Approval(int epoch, int world, String character) {
            this.epoch = epoch;
            this.world = world;
            this.character = character;
        }

        boolean matches(int currentEpoch, int currentWorld, String currentCharacter) {
            return epoch == currentEpoch && world == currentWorld && character.equalsIgnoreCase(currentCharacter);
        }

        boolean decide(boolean confirmed, int currentEpoch, int currentWorld, String currentCharacter) {
            if (decided) {
                return false;
            }
            decided = true;
            return confirmed && matches(currentEpoch, currentWorld, currentCharacter);
        }
    }
}
