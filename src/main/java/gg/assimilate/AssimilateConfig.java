package gg.assimilate;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;

@ConfigGroup(AssimilateConfig.GROUP)
public interface AssimilateConfig extends Config {
    String GROUP = "assimilate";
    String ENABLE_ALL_KEY = "enableAllSharing";
    String SITE_URL_KEY = "siteUrl";
    /** RuneLite requires this exact text on every setting that contacts another server. */
    String THIRD_PARTY_WARNING = "This feature submits your IP address to a 3rd-party server "
        + "not controlled or verified by RuneLite developers";

    @ConfigSection(name = "Data Sharing", description = "Opt-in clan reports and alerts", position = 1)
    String SHARING_SECTION = "dataSharing";

    /** Development override only. Members never need to change the clan site. */
    @ConfigItem(
        keyName = SITE_URL_KEY,
        name = "Site URL",
        description = "Clan site used for linking and opt-in reports",
        hidden = true
    )
    default String siteUrl() {
        return "https://assimilate.gg";
    }

    @ConfigItem(
        keyName = ENABLE_ALL_KEY,
        name = "Enable All Sharing",
        description = "Tick every option below, including event screenshots. "
            + "Unticking this asks whether to turn them all off. "
            + "Full log imports still require confirmation.",
        section = SHARING_SECTION,
        warning = THIRD_PARTY_WARNING,
        position = 1
    )
    default boolean enableAllSharing() {
        return false;
    }

    @ConfigItem(
        keyName = "drops",
        name = "Report Drops",
        description = "Share valuable drops with the clan",
        section = SHARING_SECTION,
        warning = THIRD_PARTY_WARNING,
        position = 2
    )
    default boolean drops() {
        return false;
    }

    @ConfigItem(
        keyName = "pets",
        name = "Report Pets",
        description = "Share pet messages",
        section = SHARING_SECTION,
        warning = THIRD_PARTY_WARNING,
        position = 3
    )
    default boolean pets() {
        return false;
    }

    @ConfigItem(
        keyName = "clogs",
        name = "Report Collection Log",
        description = "Share new collection log slots",
        section = SHARING_SECTION,
        warning = THIRD_PARTY_WARNING,
        position = 4
    )
    default boolean clogs() {
        return false;
    }

    @ConfigItem(
        keyName = "levels",
        name = "Report Levels",
        description = "Share level ups",
        section = SHARING_SECTION,
        warning = THIRD_PARTY_WARNING,
        position = 5
    )
    default boolean levels() {
        return false;
    }

    @ConfigItem(
        keyName = "diaries",
        name = "Report Diaries",
        description = "Share diary completions",
        section = SHARING_SECTION,
        warning = THIRD_PARTY_WARNING,
        position = 6
    )
    default boolean diaries() {
        return false;
    }

    @ConfigItem(
        keyName = "cas",
        name = "Report Combat Achievements",
        description = "Share combat task completions",
        section = SHARING_SECTION,
        warning = THIRD_PARTY_WARNING,
        position = 7
    )
    default boolean cas() {
        return false;
    }

    @ConfigItem(
        keyName = "kc",
        name = "Report Kill Counts",
        description = "Share kill count milestones",
        section = SHARING_SECTION,
        warning = THIRD_PARTY_WARNING,
        position = 8
    )
    default boolean kc() {
        return false;
    }

    @Range(min = 0)
    @ConfigItem(
        keyName = "minimumValue",
        name = "Minimum Drop Value",
        description = "Minimum total drop value in GP",
        section = SHARING_SECTION,
        position = 9
    )
    default int minimumValue() {
        return 1_000_000;
    }

    @ConfigItem(
        keyName = "eventDrops",
        name = "Submit Event Drops",
        description = "Send drops that count for a clan event you are in, "
            + "with a game screenshot if the event needs one. "
            + "Screenshots are public and show your chat and private messages",
        section = SHARING_SECTION,
        warning = THIRD_PARTY_WARNING,
        position = 10
    )
    default boolean eventDrops() {
        return false;
    }

    @ConfigItem(
        keyName = "rankProof",
        name = "Submit Rank Proof",
        description = "Automatically send your combat achievement tier, which awakened bosses you have killed, "
            + "and whether you own radiant oathplate, sanguine Torva or the items that make them, "
            + "so the clan can set your rank. "
            + "With this off, you can still send it yourself from the Me tab",
        section = SHARING_SECTION,
        warning = THIRD_PARTY_WARNING,
        position = 11
    )
    default boolean rankProof() {
        return false;
    }

    @ConfigItem(
        keyName = "hostAlerts",
        name = "Show Host Alerts",
        description = "Notify when an event you control is due",
        section = SHARING_SECTION,
        warning = THIRD_PARTY_WARNING,
        position = 12
    )
    default boolean hostAlerts() {
        return false;
    }
}
