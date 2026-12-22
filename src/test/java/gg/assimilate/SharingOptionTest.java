package gg.assimilate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import gg.assimilate.SharingOption.BulkAction;
import java.util.List;
import net.runelite.client.config.ConfigItem;
import org.junit.Test;

public class SharingOptionTest {
    private static final String REQUIRED_WARNING = "This feature submits your IP address to a 3rd-party server "
        + "not controlled or verified by RuneLite developers";

    @Test
    public void everythingIsOffByDefaultAndCarriesTheRequiredWarning() throws Exception {
        AssimilateConfig defaults = new AssimilateConfig() {
        };
        assertFalse(defaults.enableAllSharing());
        assertEquals(REQUIRED_WARNING, setting("enableAllSharing").warning());
        for (SharingOption option : SharingOption.values()) {
            assertFalse(option.label, option.enabled(defaults));
            assertEquals(option.configKey, setting(option.configKey).keyName());
            assertEquals(option.label, REQUIRED_WARNING, setting(option.configKey).warning());
        }
        assertEquals(1_000_000, defaults.minimumValue());
        assertEquals("https://assimilate.gg", defaults.siteUrl());
        assertTrue(setting("siteUrl").hidden());
    }

    @Test
    public void onlyTickedOptionsShare() {
        AssimilateConfig config = new AssimilateConfig() {
            @Override
            public boolean enableAllSharing() {
                return true;
            }

            @Override
            public boolean pets() {
                return true;
            }

            @Override
            public boolean hostAlerts() {
                return true;
            }
        };
        assertEquals(List.of(SharingOption.PETS, SharingOption.HOST_ALERTS), SharingOption.turnedOn(config));
        assertTrue(Dialogs.turnOffMessage(SharingOption.turnedOn(config)).contains("Pets, Host Alerts"));
        assertTrue(SharingOption.reportEnabled(config, "pet"));
        for (String type : List.of("drop", "clog", "level", "diary", "ca", "kc", "", "unknown")) {
            assertFalse(type, SharingOption.reportEnabled(config, type));
        }
    }

    @Test
    public void enableAllWorksLikeSelectAll() {
        assertEquals(BulkAction.TICK_ALL, SharingOption.bulkAction("enableAllSharing", null, "true", true));
        assertEquals(BulkAction.TICK_ALL, SharingOption.bulkAction("enableAllSharing", "false", "true", true));
        assertEquals(BulkAction.OFFER_CLEAR_ALL, SharingOption.bulkAction("enableAllSharing", "true", "false", false));
        assertEquals(BulkAction.NONE, SharingOption.bulkAction("enableAllSharing", null, "false", false));
    }

    @Test
    public void untickingOneOptionUnticksEnableAll() {
        assertEquals(BulkAction.UNTICK_BULK, SharingOption.bulkAction("levels", "true", "false", true));
        assertEquals(BulkAction.NONE, SharingOption.bulkAction("levels", "true", "false", false));
        assertEquals(BulkAction.NONE, SharingOption.bulkAction("levels", "false", "true", false));
        assertEquals(BulkAction.NONE, SharingOption.bulkAction("minimumValue", "1", "2", true));
    }

    private static ConfigItem setting(String method) throws Exception {
        return AssimilateConfig.class.getMethod(method).getAnnotation(ConfigItem.class);
    }
}
