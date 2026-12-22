package gg.assimilate;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.events.ConfigChanged;

/** Makes Enable All Sharing work like a select-all box. Runs on the Swing thread. */
final class SharingControls {
    private final Client client;
    private final ConfigManager configManager;
    private final AssimilateConfig config;
    private final Runnable openSettings;
    private boolean updating;

    SharingControls(Client client, ConfigManager configManager, AssimilateConfig config, Runnable openSettings) {
        this.client = client;
        this.configManager = configManager;
        this.config = config;
        this.openSettings = openSettings;
    }

    /** Settings clicks arrive on the Swing thread. Profile switches do not, and must not change other settings. */
    void onConfigChanged(ConfigChanged event) {
        if (!SwingUtilities.isEventDispatchThread() || updating) {
            return;
        }
        SharingOption.BulkAction action = SharingOption.bulkAction(
            event.getKey(), event.getOldValue(), event.getNewValue(), config.enableAllSharing());
        if (action != SharingOption.BulkAction.NONE) {
            SwingUtilities.invokeLater(() -> apply(action));
        }
    }

    /** Only ever turns sharing off, so no third-party warning applies. */
    void turnOffAll() {
        turnOff(SharingOption.turnedOn(config));
    }

    private void apply(SharingOption.BulkAction action) {
        boolean allTicked = config.enableAllSharing();
        List<SharingOption> on = SharingOption.turnedOn(config);
        switch (action) {
            case TICK_ALL:
                if (!allTicked) {
                    return;
                }
                // RuneLite has already shown the third-party warning for this click.
                update(() -> set(Arrays.asList(SharingOption.values()), true));
                break;
            case OFFER_CLEAR_ALL:
                if (allTicked || on.isEmpty() || !Dialogs.confirmTurnOffSharing(client.getCanvas(), on)) {
                    return;
                }
                turnOff(on);
                break;
            case UNTICK_BULK:
                if (!allTicked) {
                    return;
                }
                turnOff(Collections.emptyList());
                break;
            default:
                return;
        }
        openSettings.run(); // RuneLite does not repaint open checkboxes when a plugin changes them
    }

    private void turnOff(List<SharingOption> options) {
        update(() -> {
            set(options, false);
            configManager.setConfiguration(AssimilateConfig.GROUP, AssimilateConfig.ENABLE_ALL_KEY, false);
        });
    }

    private void set(List<SharingOption> options, boolean on) {
        for (SharingOption option : options) {
            configManager.setConfiguration(AssimilateConfig.GROUP, option.configKey, on);
        }
    }

    /** Keeps our own changes from being treated as clicks. */
    private void update(Runnable changes) {
        updating = true;
        try {
            changes.run();
        } finally {
            updating = false;
        }
    }
}
