package gg.assimilate;

import com.google.gson.JsonObject;
import java.util.EnumSet;
import java.util.Set;
import lombok.EqualsAndHashCode;
import net.runelite.api.Client;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;

/** The combat achievement tier a member has reached, and which awakened bosses they have killed. */
@EqualsAndHashCode
final class CombatProgress {
    /** Lowest first. The game counts a tier as reached once total points meet its threshold. */
    enum Tier {
        EASY("easy", VarbitID.CA_THRESHOLD_EASY),
        MEDIUM("medium", VarbitID.CA_THRESHOLD_MEDIUM),
        HARD("hard", VarbitID.CA_THRESHOLD_HARD),
        ELITE("elite", VarbitID.CA_THRESHOLD_ELITE),
        MASTER("master", VarbitID.CA_THRESHOLD_MASTER),
        GRANDMASTER("grandmaster", VarbitID.CA_THRESHOLD_GRANDMASTER);

        final String key;
        final int threshold;

        Tier(String key, int threshold) {
            this.key = key;
            this.threshold = threshold;
        }
    }

    /** The game keeps 32 tasks in each CA_TASK_COMPLETED value, so a task's bit is its ID modulo 32. */
    enum AwakenedBoss {
        /** Task 517, "Duke Sucellus Sleeper". */
        DUKE("duke", VarPlayerID.CA_TASK_COMPLETED_16, 517),
        /** Task 508, "Leviathan Sleeper". */
        LEVIATHAN("leviathan", VarPlayerID.CA_TASK_COMPLETED_15, 508),
        /** Task 490, "Vardorvis Sleeper". */
        VARDORVIS("vardorvis", VarPlayerID.CA_TASK_COMPLETED_15, 490),
        /** Task 499, "Whispered". */
        WHISPERER("whisperer", VarPlayerID.CA_TASK_COMPLETED_15, 499);

        final String key;
        private final int varp;
        private final int mask;

        AwakenedBoss(String key, int varp, int taskId) {
            this.key = key;
            this.varp = varp;
            this.mask = 1 << (taskId % Integer.SIZE);
        }

        private boolean isKilled(Client client) {
            return (client.getVarpValue(varp) & mask) != 0;
        }
    }

    private final String tier;
    private final Set<AwakenedBoss> killed;

    private CombatProgress(String tier, Set<AwakenedBoss> killed) {
        this.tier = tier;
        this.killed = killed;
    }

    /** Null while the game has not loaded the thresholds, because everything would look unfinished. */
    static CombatProgress read(Client client) {
        int points = client.getVarbitValue(VarbitID.CA_POINTS);
        String reached = "none";
        int previous = 0;
        for (Tier tier : Tier.values()) {
            int threshold = client.getVarbitValue(tier.threshold);
            if (threshold <= previous) {
                return null;
            }
            if (points >= threshold) {
                reached = tier.key;
            }
            previous = threshold;
        }
        Set<AwakenedBoss> killed = EnumSet.noneOf(AwakenedBoss.class);
        for (AwakenedBoss boss : AwakenedBoss.values()) {
            if (boss.isKilled(client)) {
                killed.add(boss);
            }
        }
        return new CombatProgress(reached, killed);
    }

    JsonObject toJson() {
        JsonObject awakened = new JsonObject();
        for (AwakenedBoss boss : AwakenedBoss.values()) {
            awakened.addProperty(boss.key, killed.contains(boss));
        }
        JsonObject json = new JsonObject();
        json.addProperty("tier", tier);
        json.add("awakened", awakened);
        return json;
    }

    String tierLabel() {
        return Character.toUpperCase(tier.charAt(0)) + tier.substring(1);
    }

    String awakenedLabel() {
        return killed.size() + "/" + AwakenedBoss.values().length;
    }

    /** A lower tier counts too, because new tasks can raise the bar. */
    boolean isNewerThan(JsonObject saved) {
        JsonObject savedKills = Json.object(saved, "awakened");
        return !tier.equals(Json.string(saved, "tier"))
            || killed.stream().anyMatch(boss -> !Json.flag(savedKills, boss.key));
    }
}
