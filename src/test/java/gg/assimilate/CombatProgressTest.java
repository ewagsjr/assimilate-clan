package gg.assimilate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import org.junit.Test;

public class CombatProgressTest {
    private final FakeGame game = new FakeGame();

    @Test
    public void tierFollowsTheGamesOwnThresholds() {
        game.loadThresholds();
        assertEquals("none", tierAt(0));
        assertEquals("none", tierAt(40));
        assertEquals("easy", tierAt(41));
        assertEquals("medium", tierAt(169));
        assertEquals("hard", tierAt(1_099));
        assertEquals("elite", tierAt(1_100));
        assertEquals("master", tierAt(2_696));
        assertEquals("grandmaster", tierAt(2_697));

        game.varbits.put(VarbitID.CA_THRESHOLD_GRANDMASTER, 2_800); // new tasks raise the bar
        assertEquals("master", tierAt(2_697));
    }

    @Test
    public void eachAwakenedKillIsReadFromItsOwnTask() {
        game.loadThresholds();
        assertEquals(awakened(false, false, false, false), awakenedNow());
        // The neighboring tasks, which must not count.
        game.completeTask(VarPlayerID.CA_TASK_COMPLETED_15, 9);
        game.completeTask(VarPlayerID.CA_TASK_COMPLETED_15, 20);
        game.completeTask(VarPlayerID.CA_TASK_COMPLETED_16, 4);
        assertEquals(awakened(false, false, false, false), awakenedNow());

        game.completeTask(VarPlayerID.CA_TASK_COMPLETED_16, 5); // 517 = 16 * 32 + 5
        assertEquals(awakened(true, false, false, false), awakenedNow());
        game.completeTask(VarPlayerID.CA_TASK_COMPLETED_15, 28); // 508 = 15 * 32 + 28
        assertEquals(awakened(true, true, false, false), awakenedNow());
        game.completeTask(VarPlayerID.CA_TASK_COMPLETED_15, 10); // 490 = 15 * 32 + 10
        assertEquals(awakened(true, true, true, false), awakenedNow());
        game.completeTask(VarPlayerID.CA_TASK_COMPLETED_15, 19); // 499 = 15 * 32 + 19
        assertEquals(awakened(true, true, true, true), awakenedNow());
    }

    @Test
    public void progressIsUnknownUntilEveryThresholdLoads() {
        game.varbits.put(VarbitID.CA_POINTS, 500);
        assertNull(CombatProgress.read(game.client));
        game.loadThresholds();
        game.varbits.remove(VarbitID.CA_THRESHOLD_MASTER);
        assertNull(CombatProgress.read(game.client));
    }

    private String tierAt(int points) {
        game.varbits.put(VarbitID.CA_POINTS, points);
        return Json.string(CombatProgress.read(game.client).toJson(), "tier");
    }

    private String awakenedNow() {
        return CombatProgress.read(game.client).toJson().get("awakened").toString();
    }

    private static String awakened(boolean duke, boolean leviathan, boolean vardorvis, boolean whisperer) {
        return "{\"duke\":" + duke + ",\"leviathan\":" + leviathan + ",\"vardorvis\":" + vardorvis
            + ",\"whisperer\":" + whisperer + "}";
    }
}
