package gg.assimilate;

import java.util.Set;
import net.runelite.api.gameval.ItemID;

/**
 * Untradeable gear that proves an achievement, so owning any one of a proof's items is enough.
 * Bank placeholders have their own item IDs, so they never match.
 */
enum GearProof {
    /** Radiant oathplate, or the finished sigil that makes it. */
    RADIANT("radiant",
        ItemID.RADIANT_OATHPLATE_HELM,
        ItemID.RADIANT_OATHPLATE_CHEST,
        ItemID.RADIANT_OATHPLATE_LEGS,
        ItemID.PURIFYING_SIGIL),
    /** Sanguine Torva, or the ancient blood ornament kit that makes it. The kit needs all four awakened kills. */
    BLORVA("blorva",
        ItemID.TORVA_HELM_SANGUINE,
        ItemID.TORVA_CHEST_SANGUINE,
        ItemID.TORVA_LEGS_SANGUINE,
        ItemID.DT2_SANGUINE_TORVA_KIT);

    final String key;
    private final Set<Integer> itemIds;

    GearProof(String key, Integer... itemIds) {
        this.key = key;
        this.itemIds = Set.of(itemIds);
    }

    boolean includes(int itemId) {
        return itemIds.contains(itemId);
    }
}
