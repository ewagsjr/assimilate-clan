package gg.assimilate;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Which drops count for an event right now, as listed by the clan site for one linked character. Checked before
 * taking a screenshot, so nothing else is captured or sent. The site still makes the final decision.
 */
final class DropRules {
    static final DropRules NONE = new DropRules(ClanLink.NONE, 0, Map.of());

    /** Long enough to survive a short outage, short enough that an old event does not linger. */
    private static final long MAX_AGE = 600;

    enum Match { NONE, COUNTS, NEEDS_SCREENSHOT }

    private final ClanLink link;
    private final long loadedAt;
    private final Map<String, Match> matches;

    private DropRules(ClanLink link, long loadedAt, Map<String, Match> matches) {
        this.link = link;
        this.loadedAt = loadedAt;
        this.matches = matches;
    }

    static DropRules parse(JsonObject state, ClanLink link, long now) {
        Map<String, Match> matches = new HashMap<>();
        for (JsonElement element : Json.array(state, "dropRules")) {
            JsonObject rule = element.getAsJsonObject();
            Match match = Json.flag(rule, "proof") ? Match.NEEDS_SCREENSHOT : Match.COUNTS;
            for (JsonElement itemId : Json.array(rule, "itemIds")) {
                String key = key(Json.string(rule, "source"), itemId.getAsInt());
                matches.merge(key, match, (a, b) -> a == Match.NEEDS_SCREENSHOT ? a : b);
            }
        }
        return new DropRules(link, now, matches);
    }

    Match match(ClanLink currentLink, String source, int itemId, long now) {
        if (link != currentLink || now - loadedAt > MAX_AGE) {
            return Match.NONE;
        }
        return matches.getOrDefault(key(source, itemId), Match.NONE);
    }

    private static String key(String source, int itemId) {
        return itemId + "|" + source.toLowerCase(Locale.ROOT);
    }
}
