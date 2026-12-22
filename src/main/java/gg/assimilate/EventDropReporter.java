package gg.assimilate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.runelite.api.ChatMessageType;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatColorType;
import net.runelite.client.chat.ChatMessageBuilder;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStack;
import net.runelite.client.ui.DrawManager;

/** Submits drops that count for a clan event, with a screenshot if the event needs one. Runs on the client thread. */
final class EventDropReporter {
    /** The same drop can arrive through more than one RuneLite event. */
    private static final long DUPLICATE_WINDOW = 3;
    /** About a second, so the loot and its chat message are on screen. */
    private static final int SCREENSHOT_DELAY_TICKS = 2;

    private final ClientThread clientThread;
    private final ChatMessageManager chat;
    private final DrawManager drawManager;
    private final ItemManager items;
    private final AssimilateConfig config;
    private final GameSession session;
    private final ClanSync sync;
    private final Map<String, Long> recent = new HashMap<>();
    private final List<Kill> waiting = new ArrayList<>();

    EventDropReporter(ClientThread clientThread, ChatMessageManager chat, DrawManager drawManager,
                      ItemManager items, AssimilateConfig config, GameSession session, ClanSync sync) {
        this.clientThread = clientThread;
        this.chat = chat;
        this.drawManager = drawManager;
        this.items = items;
        this.config = config;
        this.session = session;
        this.sync = sync;
    }

    void onLoot(String lootSource, Collection<ItemStack> stacks) {
        String source = GameText.normalSpaces(lootSource).trim();
        ClanLink link = sync.currentLink();
        if (source.isEmpty() || !SharingOption.EVENT_DROPS.enabled(config) || !link.isLinked() || !isPlaying(link)) {
            return;
        }
        Map<Integer, Integer> quantities = new LinkedHashMap<>();
        for (ItemStack stack : stacks) {
            quantities.merge(items.canonicalize(stack.getId()), stack.getQuantity(), Integer::sum); // counts notes too
        }
        long now = Instant.now().getEpochSecond();
        recent.values().removeIf(seenAt -> seenAt < now - DUPLICATE_WINDOW);
        List<Integer> counting = new ArrayList<>();
        boolean needsScreenshot = false;
        for (Map.Entry<Integer, Integer> item : quantities.entrySet()) {
            DropRules.Match match = sync.dropRules().match(link, source, item.getKey(), now);
            String key = item.getKey() + "|" + item.getValue() + "|" + source;
            if (match != DropRules.Match.NONE && recent.putIfAbsent(key, now) == null) {
                counting.add(item.getKey());
                needsScreenshot |= match == DropRules.Match.NEEDS_SCREENSHOT;
            }
        }
        if (counting.isEmpty()) {
            return;
        }
        Kill kill = new Kill(link, source, counting, quantities, now);
        if (needsScreenshot) {
            waiting.add(kill);
        } else {
            submit(kill, null);
        }
    }

    void onGameTick() {
        Iterator<Kill> kills = waiting.iterator();
        while (kills.hasNext()) {
            Kill kill = kills.next();
            if (!isPlaying(kill.link)) {
                kills.remove(); // the screen now belongs to another character
            } else if (--kill.ticksUntilScreenshot <= 0) {
                kills.remove();
                takeScreenshot(kill);
            }
        }
    }

    void stop() {
        waiting.clear();
    }

    private void takeScreenshot(Kill kill) {
        drawManager.requestNextFrameListener(frame -> submit(kill, new Screenshot(label(kill), frame)));
    }

    /** Says whose drop it is, since the loot can be hard to spot. */
    private String label(Kill kill) {
        String drops = kill.itemIds.stream()
            .map(id -> itemName(id) + (kill.quantities.get(id) > 1 ? " x" + kill.quantities.get(id) : ""))
            .collect(Collectors.joining(", "));
        return String.join(" · ", session.character(), drops, kill.source, Format.dropTime(kill.timestamp));
    }

    private String itemName(int itemId) {
        return items.getItemComposition(itemId).getMembersName();
    }

    private void submit(Kill kill, Screenshot screenshot) {
        for (int itemId : kill.itemIds) {
            sync.submitDrop(new EventDrop(kill.link, kill.source, itemId, itemName(itemId), kill.quantities.get(itemId),
                kill.timestamp, screenshot, message -> tell(kill.link, message)));
        }
    }

    private void tell(ClanLink link, String message) {
        clientThread.invokeLater(() -> {
            if (isPlaying(link)) {
                String formatted = new ChatMessageBuilder()
                    .append(ChatColorType.NORMAL)
                    .append("[Assimilate] ")
                    .append(ChatColorType.HIGHLIGHT)
                    .append(message)
                    .build();
                chat.queue(QueuedMessage.builder()
                    .type(ChatMessageType.CONSOLE)
                    .runeLiteFormattedMessage(formatted)
                    .build());
            }
        });
    }

    private boolean isPlaying(ClanLink link) {
        return session.isLoggedIn() && link.character.equalsIgnoreCase(session.character());
    }

    /** The counting drops from one kill, chest or pickpocket. They share a screenshot. */
    private static final class Kill {
        final ClanLink link;
        final String source;
        final List<Integer> itemIds;
        final Map<Integer, Integer> quantities;
        final long timestamp;
        int ticksUntilScreenshot = SCREENSHOT_DELAY_TICKS;

        Kill(ClanLink link, String source, List<Integer> itemIds, Map<Integer, Integer> quantities, long timestamp) {
            this.link = link;
            this.source = source;
            this.itemIds = itemIds;
            this.quantities = quantities;
            this.timestamp = timestamp;
        }
    }
}
