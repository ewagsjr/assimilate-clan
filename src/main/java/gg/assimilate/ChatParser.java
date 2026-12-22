package gg.assimilate;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Recognizes achievements in English game messages. */
final class ChatParser {
    private static final Pattern TAGS = Pattern.compile("<[^>]*>|@[^@]*@");
    private static final Pattern COLLECTION_LOG = Pattern.compile("New item added to your collection log: (.+)");
    private static final Pattern COMBAT_TASK = ignoreCase(
        "Congratulations, you've completed (?:an? |the )?(?:\\w+ )?combat task: (.+?)(?:\\. )?(?:\\(.*)?$");
    private static final Pattern KILL_COUNT = ignoreCase(
        "Your (.+?) (?:kill|chest|completion|success) count is: ([0-9,]+)\\.?");
    private static final Pattern LEVEL = ignoreCase(
        "Congratulations, you(?:'ve| have) just advanced (?:a|an) (.+?) level\\.");
    private static final Pattern DIARY_AREA = ignoreCase(
        "Congratulations! You have completed all of the (easy|medium|hard|elite) tasks in the (.+?) area[!.]?");
    private static final Pattern DIARY = ignoreCase(
        "Congratulations! You have completed (?:all of )?the (.+?)(?: tasks| diary)\\.?");
    private static final Set<String> PET_MESSAGES = Set.of(
        "You have a funny feeling like you're being followed.",
        "You feel something weird sneaking into your backpack.",
        "You have a funny feeling like you would have been followed...");

    private ChatParser() {
    }

    static Optional<FeedEvent> parse(String message) {
        String text = GameText.normalSpaces(TAGS.matcher(message).replaceAll("")).trim();
        if (PET_MESSAGES.contains(text)) {
            return Optional.of(FeedEvent.message("pet", "Pet Drop"));
        }
        Matcher match = COLLECTION_LOG.matcher(text);
        if (match.matches()) {
            return Optional.of(FeedEvent.message("clog", match.group(1)));
        }
        match = COMBAT_TASK.matcher(text);
        if (match.matches()) {
            return Optional.of(FeedEvent.message("ca", match.group(1)));
        }
        match = KILL_COUNT.matcher(text);
        if (match.matches()) {
            String boss = match.group(1);
            String item = boss + " · " + match.group(2);
            return Optional.of(new FeedEvent("kc", item, null, 1, 0, boss, Instant.now().getEpochSecond()));
        }
        match = LEVEL.matcher(text);
        if (match.matches()) {
            return Optional.of(FeedEvent.message("level", match.group(1) + " Level Up"));
        }
        match = DIARY_AREA.matcher(text);
        if (match.matches()) {
            return Optional.of(FeedEvent.message("diary", match.group(1) + " " + match.group(2) + " Diary"));
        }
        match = DIARY.matcher(text);
        if (match.matches()) {
            return Optional.of(FeedEvent.message("diary", match.group(1) + " Diary"));
        }
        return Optional.empty();
    }

    private static Pattern ignoreCase(String regex) {
        return Pattern.compile(regex, Pattern.CASE_INSENSITIVE);
    }
}
