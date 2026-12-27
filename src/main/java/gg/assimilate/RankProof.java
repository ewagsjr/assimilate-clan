package gg.assimilate;

import com.google.gson.JsonObject;
import java.util.Set;
import lombok.EqualsAndHashCode;

/** What the clan site needs to set a member's rank. Anything not known yet is left out, never sent as false. */
@EqualsAndHashCode
final class RankProof {
    private final CombatProgress combat; // null when unknown
    private final Set<GearProof> gear; // anything missing has only not been seen

    RankProof(CombatProgress combat, Set<GearProof> gear) {
        this.combat = combat;
        this.gear = Set.copyOf(gear);
    }

    boolean isEmpty() {
        return combat == null && gear.isEmpty();
    }

    /** Null while unknown. */
    CombatProgress combat() {
        return combat;
    }

    boolean has(GearProof proof) {
        return gear.contains(proof);
    }

    /** True if the site's saved copy, in the same format as {@link #toJson}, is missing something known here. */
    boolean isNewerThan(JsonObject saved) {
        if (combat != null && combat.isNewerThan(Json.object(saved, "combat"))) {
            return true;
        }
        return gear.stream().anyMatch(proof -> !Json.flag(saved, proof.key));
    }

    JsonObject toJson() {
        JsonObject json = new JsonObject();
        if (combat != null) {
            json.add("combat", combat.toJson());
        }
        for (GearProof proof : GearProof.values()) {
            if (gear.contains(proof)) {
                json.addProperty(proof.key, true);
            }
        }
        return json;
    }
}
