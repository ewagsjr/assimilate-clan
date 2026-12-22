package gg.assimilate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Text formatting for the panel. */
final class Format {
    private static final int THOUSAND = 1_000;
    private static final int MILLION = 1_000_000;
    private static final Pattern WORD = Pattern.compile("[a-z][a-z'’]*");
    private static final Set<String> MINOR_WORDS = Set.of("of", "the", "a", "an", "and", "in", "to");
    private static final DateTimeFormatter START_TIME = DateTimeFormatter.ofPattern("EEE h:mm a", Locale.ENGLISH);

    private static final DateTimeFormatter DROP_TIME = DateTimeFormatter.ofPattern("MMM d, h:mm a z", Locale.ENGLISH);

    private Format() {
    }

    /** Rounded to one decimal place, such as 14.2M. */
    static String gp(long value) {
        long unit = unit(value);
        return BigDecimal.valueOf(value)
            .divide(BigDecimal.valueOf(unit), 1, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString() + suffix(unit);
    }

    /** Unrounded, so a setting is shown exactly as it applies. */
    static String exactGp(int value) {
        long unit = unit(value);
        return BigDecimal.valueOf(value)
            .divide(BigDecimal.valueOf(unit))
            .stripTrailingZeros()
            .toPlainString() + suffix(unit);
    }

    static String titleCase(String value) {
        Matcher words = WORD.matcher(value.toLowerCase(Locale.ENGLISH));
        StringBuffer result = new StringBuffer();
        while (words.find()) {
            String word = words.group();
            boolean minor = words.start() > 0 && MINOR_WORDS.contains(word);
            String replacement = minor ? word : Character.toUpperCase(word.charAt(0)) + word.substring(1);
            words.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }
        return words.appendTail(result).toString();
    }

    static String startTime(long epochSecond) {
        return START_TIME.withZone(ZoneId.systemDefault()).format(Instant.ofEpochSecond(epochSecond));
    }

    /** Names the time zone, because event staff may be in another one. */
    static String dropTime(long epochSecond) {
        return DROP_TIME.withZone(ZoneId.systemDefault()).format(Instant.ofEpochSecond(epochSecond));
    }

    /** Rounds up to the next minute, so a running event never shows 0m. */
    static String timeLeft(long seconds) {
        long minutes = 1 + (seconds - 1) / 60;
        if (minutes >= 1440) {
            return minutes / 1440 + "d " + minutes % 1440 / 60 + "h";
        }
        return minutes >= 60 ? minutes / 60 + "h " + minutes % 60 + "m" : minutes + "m";
    }

    private static long unit(long value) {
        if (value >= MILLION) {
            return MILLION;
        }
        return value >= THOUSAND ? THOUSAND : 1;
    }

    private static String suffix(long unit) {
        if (unit == MILLION) {
            return "M";
        }
        return unit == THOUSAND ? "K" : "";
    }
}
