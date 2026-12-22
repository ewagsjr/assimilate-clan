package gg.assimilate;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Records what the panel asked for, in order. */
final class RecordingActions implements ClanActions {
    final List<String> calls = new ArrayList<>();
    final List<JsonObject> bodies = new ArrayList<>();
    final List<Consumer<String>> linkResults = new ArrayList<>();

    @Override
    public void send(String path, JsonObject body) {
        calls.add(path);
        bodies.add(body);
    }

    @Override
    public void link(String code, Consumer<String> onResult) {
        calls.add("link " + code);
        linkResults.add(onResult);
    }

    @Override
    public void unlink() {
        calls.add("unlink");
    }

    @Override
    public void refreshGroups() {
        calls.add("refreshGroups");
    }

    @Override
    public void refreshDrops() {
        calls.add("refreshDrops");
    }

    @Override
    public void previewCollectionLog() {
        calls.add("previewCollectionLog");
    }

    @Override
    public void openSettings() {
        calls.add("openSettings");
    }

    @Override
    public void turnOffSharing() {
        calls.add("turnOffSharing");
    }

    @Override
    public void panelOpened() {
        calls.add("panelOpened");
    }
}
