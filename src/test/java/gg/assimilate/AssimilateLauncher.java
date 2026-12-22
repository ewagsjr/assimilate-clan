package gg.assimilate;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

/** Starts a development client with this plugin: ./gradlew run. The build and tests never run it. */
public final class AssimilateLauncher {
    public static void main(String[] args) throws Exception {
        DevTools.markLocalLaunch();
        ExternalPluginManager.loadBuiltin(AssimilatePlugin.class);
        RuneLite.main(args);
    }
}
