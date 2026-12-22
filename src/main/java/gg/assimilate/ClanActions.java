package gg.assimilate;

import com.google.gson.JsonObject;
import java.util.function.Consumer;

/** What the panel can ask the plugin to do. Called on the Swing thread. */
interface ClanActions {
    /** Posts a member's choice, such as an RSVP, to the clan site. */
    void send(String path, JsonObject body);

    /** The result is an error message, or empty if the form is no longer needed. */
    void link(String code, Consumer<String> onResult);

    void unlink();

    void refreshGroups();

    void refreshDrops();

    void previewCollectionLog();

    void openSettings();

    void turnOffSharing();

    void panelOpened();
}
