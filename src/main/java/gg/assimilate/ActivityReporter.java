package gg.assimilate;

import java.time.Instant;
import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Skill;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.StatChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStack;

/** Turns game events into feed reports for the options a member has turned on. Runs on the client thread. */
final class ActivityReporter {
    private final GameSession session;
    private final AssimilateConfig config;
    private final ItemManager items;
    private final ClanSync sync;
    private final Map<Skill, Integer> levels = new EnumMap<>(Skill.class);

    ActivityReporter(GameSession session, AssimilateConfig config, ItemManager items, ClanSync sync) {
        this.session = session;
        this.config = config;
        this.items = items;
        this.sync = sync;
    }

    /** Forgets known levels, so another character's levels are not reported as gains. */
    void reset() {
        levels.clear();
    }

    void onChatMessage(ChatMessage event) {
        // Other players can write anything in chat, so only messages from the game count.
        ChatMessageType type = event.getType();
        if (type == ChatMessageType.GAMEMESSAGE || type == ChatMessageType.SPAM || type == ChatMessageType.MESBOX) {
            // Levels come from stat changes, which would otherwise report each one twice.
            ChatParser.parse(event.getMessage())
                .filter(report -> !report.type.equals("level"))
                .ifPresent(this::report);
        }
    }

    void onStatChanged(StatChanged event) {
        Integer previous = levels.put(event.getSkill(), event.getLevel());
        if (previous != null && event.getLevel() > previous) {
            report(FeedEvent.message("level", event.getSkill().getName() + " Level " + event.getLevel()));
        }
    }

    void onLoot(String source, Collection<ItemStack> stacks) {
        if (!session.isLoggedIn() || !SharingOption.DROPS.enabled(config)) {
            return;
        }
        for (ItemStack stack : stacks) {
            long price = items.getItemPrice(stack.getId());
            int quantity = stack.getQuantity();
            if (FeedEvent.reportDrop(price, quantity, config.minimumValue())) {
                String name = items.getItemComposition(stack.getId()).getName();
                report(new FeedEvent("drop", name, stack.getId(), quantity, price * quantity,
                    source == null ? "" : source, Instant.now().getEpochSecond()));
            }
        }
    }

    private void report(FeedEvent event) {
        if (session.isLoggedIn() && SharingOption.reportEnabled(config, event.type)) {
            sync.report(event);
        }
    }
}
