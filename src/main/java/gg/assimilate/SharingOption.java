package gg.assimilate;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** The individual sharing settings. Enable All Sharing only ticks or clears these; it shares nothing itself. */
enum SharingOption {
    DROPS("Drops", "drops", "drop", AssimilateConfig::drops),
    PETS("Pets", "pets", "pet", AssimilateConfig::pets),
    COLLECTION_LOG("Collection Log", "clogs", "clog", AssimilateConfig::clogs),
    LEVELS("Levels", "levels", "level", AssimilateConfig::levels),
    DIARIES("Diaries", "diaries", "diary", AssimilateConfig::diaries),
    COMBAT_ACHIEVEMENTS("Combat Achievements", "cas", "ca", AssimilateConfig::cas),
    KILL_COUNTS("Kill Counts", "kc", "kc", AssimilateConfig::kc),
    EVENT_DROPS("Event Drops", "eventDrops", null, AssimilateConfig::eventDrops),
    RANK_PROOF("Rank Proof", "rankProof", null, AssimilateConfig::rankProof),
    HOST_ALERTS("Host Alerts", "hostAlerts", null, AssimilateConfig::hostAlerts);

    final String label;
    final String configKey;
    private final String reportType; // null when the option sends no reports
    private final Predicate<AssimilateConfig> setting;

    SharingOption(String label, String configKey, String reportType, Predicate<AssimilateConfig> setting) {
        this.label = label;
        this.configKey = configKey;
        this.reportType = reportType;
        this.setting = setting;
    }

    boolean enabled(AssimilateConfig config) {
        return setting.test(config);
    }

    static List<SharingOption> turnedOn(AssimilateConfig config) {
        List<SharingOption> on = new ArrayList<>();
        for (SharingOption option : values()) {
            if (option.enabled(config)) {
                on.add(option);
            }
        }
        return on;
    }

    static boolean reportEnabled(AssimilateConfig config, String type) {
        for (SharingOption option : values()) {
            if (type.equals(option.reportType)) {
                return option.enabled(config);
            }
        }
        return false;
    }

    enum BulkAction { NONE, TICK_ALL, OFFER_CLEAR_ALL, UNTICK_BULK }

    /** What a click on one sharing setting should do to the others. */
    static BulkAction bulkAction(String key, String oldValue, String newValue, boolean allTicked) {
        boolean wasOn = "true".equals(oldValue);
        boolean isOn = "true".equals(newValue);
        if (wasOn == isOn) {
            return BulkAction.NONE;
        }
        if (key.equals(AssimilateConfig.ENABLE_ALL_KEY)) {
            return isOn ? BulkAction.TICK_ALL : BulkAction.OFFER_CLEAR_ALL;
        }
        for (SharingOption option : values()) {
            if (option.configKey.equals(key)) {
                return allTicked && !isOn ? BulkAction.UNTICK_BULK : BulkAction.NONE;
            }
        }
        return BulkAction.NONE;
    }
}
