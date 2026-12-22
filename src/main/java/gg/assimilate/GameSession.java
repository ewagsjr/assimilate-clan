package gg.assimilate;

import java.util.concurrent.atomic.AtomicInteger;
import net.runelite.api.GameState;

/**
 * Who is playing right now. Updated on the client thread and readable from any thread.
 *
 * <p>The epoch changes whenever the character or settings change. Work that finishes in a later epoch than it
 * started in is stale and must be dropped, so one character's data never reaches another.
 */
final class GameSession {
    private final AtomicInteger epoch = new AtomicInteger();
    private volatile boolean loggedIn;
    private volatile String character = "";
    private volatile String launcherCharacter = "";
    private volatile int world;

    /** Loading screens, world hops and brief disconnects are still the same login. */
    static boolean staysLoggedIn(boolean loggedIn, GameState state) {
        return loggedIn
            && (state == GameState.LOADING || state == GameState.HOPPING || state == GameState.CONNECTION_LOST);
    }

    int epoch() {
        return epoch.get();
    }

    boolean isCurrent(int startedIn) {
        return epoch.get() == startedIn;
    }

    void startNewEpoch() {
        epoch.incrementAndGet();
    }

    boolean isLoggedIn() {
        return loggedIn;
    }

    void setLoggedIn(boolean loggedIn) {
        this.loggedIn = loggedIn;
    }

    /** The logged-in character, or empty. */
    String character() {
        return character;
    }

    void setCharacter(String character) {
        this.character = character;
    }

    /** The character the Jagex Launcher picked, or empty. Only known on the login screen. */
    String launcherCharacter() {
        return launcherCharacter;
    }

    void setLauncherCharacter(String launcherCharacter) {
        this.launcherCharacter = launcherCharacter;
    }

    int world() {
        return world;
    }

    void setWorld(int world) {
        this.world = world;
    }
}
