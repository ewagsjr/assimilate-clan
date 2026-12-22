package gg.assimilate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.EnumSet;
import java.util.Set;
import net.runelite.api.GameState;
import org.junit.Test;

public class GameSessionTest {
    @Test
    public void loadingScreensKeepTheSession() {
        Set<GameState> sameLogin = EnumSet.of(GameState.LOADING, GameState.HOPPING, GameState.CONNECTION_LOST);
        for (GameState state : GameState.values()) {
            assertEquals(state.name(), sameLogin.contains(state), GameSession.staysLoggedIn(true, state));
            assertFalse(state.name(), GameSession.staysLoggedIn(false, state));
        }
    }

    @Test
    public void newEpochMakesEarlierWorkStale() {
        GameSession session = new GameSession();
        int before = session.epoch();
        assertTrue(session.isCurrent(before));
        session.startNewEpoch();
        assertFalse(session.isCurrent(before));
    }
}
