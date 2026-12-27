package gg.assimilate;

import net.runelite.client.config.ConfigManager;

/** Remembers on this computer which gear each character has been seen with, so it can be sent later. */
class GearMemory {
    private static final String KEY_PREFIX = "seen_";

    private final ConfigManager configManager;

    GearMemory(ConfigManager configManager) {
        this.configManager = configManager;
    }

    /** True for the values saved here, which are not settings a member changed. */
    static boolean isMemoryKey(String configKey) {
        return configKey.startsWith(KEY_PREFIX);
    }

    /** RuneLite keeps these values separately for each character and game mode. */
    boolean hasSeen(GearProof proof) {
        return Boolean.parseBoolean(
            configManager.getRSProfileConfiguration(AssimilateConfig.GROUP, KEY_PREFIX + proof.key));
    }

    void remember(GearProof proof) {
        configManager.setRSProfileConfiguration(AssimilateConfig.GROUP, KEY_PREFIX + proof.key, true);
    }
}
