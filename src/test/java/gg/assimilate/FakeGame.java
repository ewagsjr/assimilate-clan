package gg.assimilate;

import java.lang.reflect.Proxy;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Player;
import net.runelite.api.WorldType;
import net.runelite.api.gameval.VarbitID;

/** A stand-in for the game with only what the rank proof reads. Any other call fails the test. */
final class FakeGame {
    final Map<Integer, Integer> varbits = new HashMap<>();
    final Map<Integer, Integer> varps = new HashMap<>();
    final Map<Integer, ItemContainer> containers = new HashMap<>();
    final Set<WorldType> worldTypes = EnumSet.of(WorldType.MEMBERS);
    String character = "Spec Iron";
    GameState state = GameState.LOGGED_IN;

    final Client client = fake(Client.class, (method, argument) -> {
        switch (method) {
            case "getVarbitValue":
                return varbits.getOrDefault(argument, 0);
            case "getVarpValue":
                return varps.getOrDefault(argument, 0);
            case "getItemContainer":
                return containers.get(argument);
            case "getWorldType":
                return worldTypes;
            case "getGameState":
                return state;
            case "getLocalPlayer":
                return character.isEmpty() ? null : fake(Player.class, (name, unused) -> character);
            default:
                throw new AssertionError("Unexpected call: " + method);
        }
    });

    /** Thresholds the game used in December 2026. The plugin must read them, not assume them. */
    void loadThresholds() {
        varbits.put(VarbitID.CA_THRESHOLD_EASY, 41);
        varbits.put(VarbitID.CA_THRESHOLD_MEDIUM, 169);
        varbits.put(VarbitID.CA_THRESHOLD_HARD, 436);
        varbits.put(VarbitID.CA_THRESHOLD_ELITE, 1_100);
        varbits.put(VarbitID.CA_THRESHOLD_MASTER, 1_965);
        varbits.put(VarbitID.CA_THRESHOLD_GRANDMASTER, 2_697);
    }

    void completeTask(int varp, int bit) {
        varps.merge(varp, 1 << bit, (before, added) -> before | added);
    }

    ItemContainer container(int id, Item... items) {
        return fake(ItemContainer.class, (method, argument) -> method.equals("getId") ? (Object) id : items);
    }

    private interface Answer {
        Object to(String method, Object argument);
    }

    private static <T> T fake(Class<T> type, Answer answer) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
            (proxy, method, arguments) -> answer.to(method.getName(), arguments == null ? null : arguments[0])));
    }
}
