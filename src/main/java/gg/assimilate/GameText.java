package gg.assimilate;

import net.runelite.api.Client;
import net.runelite.api.Player;

/** Names as people type them. The game separates words with non-breaking spaces. */
final class GameText {
    private GameText() {
    }

    static String normalSpaces(String text) {
        return text == null ? "" : text.replace('\u00a0', ' ');
    }

    /** The logged-in character's name, or empty while the game is still loading it. */
    static String playerName(Client client) {
        Player player = client.getLocalPlayer();
        return player == null ? "" : normalSpaces(player.getName());
    }
}
