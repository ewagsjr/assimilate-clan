package gg.assimilate;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.StandardCopyOption;
import net.runelite.client.util.Filepath;

/** Local-only device tokens, one per site and character. Never stored in synced config. */
final class CredentialStore {
    private final Filepath file;
    private final Gson gson;

    CredentialStore(Filepath file, Gson gson) {
        this.file = file;
        this.gson = gson;
    }

    String token(String site, String rsn) {
        try {
            for (JsonElement link : load()) {
                if (matches(link, site, rsn)) {
                    return link.getAsJsonObject().get("token").getAsString();
                }
            }
        } catch (IOException | RuntimeException e) {
            // Unreadable means not linked; the player can link again.
        }
        return "";
    }

    void save(String site, String token, String rsn) throws IOException {
        JsonArray links = without(site, rsn);
        JsonObject link = new JsonObject();
        link.addProperty("site", site);
        link.addProperty("rsn", rsn);
        link.addProperty("token", token);
        links.add(link);
        write(links);
    }

    void remove(String site, String rsn) throws IOException {
        JsonArray links = without(site, rsn);
        if (links.size() == 0) {
            file.deleteIfExists();
        } else {
            write(links);
        }
    }

    private JsonArray without(String site, String rsn) throws IOException {
        JsonArray kept = new JsonArray();
        for (JsonElement link : load()) {
            if (!matches(link, site, rsn)) {
                kept.add(link);
            }
        }
        return kept;
    }

    /** Read errors propagate, so a save can never drop the other characters' links. */
    private JsonArray load() throws IOException {
        JsonArray links = new JsonArray();
        if (!file.exists()) {
            return links;
        }
        JsonObject data;
        try (Reader reader = file.openReader()) {
            data = gson.fromJson(reader, JsonObject.class);
        } catch (JsonParseException e) {
            return links; // corrupt: nothing left to keep
        }
        if (data == null) {
            return links;
        }
        for (JsonElement link : Json.array(data, "links")) {
            if (isValid(link)) {
                links.add(link);
            }
        }
        if (!data.has("links") && isValid(data)) {
            links.add(data); // early builds saved a single link at the top level
        }
        return links;
    }

    private static boolean isValid(JsonElement link) {
        if (!link.isJsonObject()) {
            return false;
        }
        JsonObject fields = link.getAsJsonObject();
        return isText(fields, "site") && isText(fields, "rsn") && isText(fields, "token");
    }

    private static boolean isText(JsonObject fields, String key) {
        return fields.has(key) && fields.get(key).isJsonPrimitive();
    }

    private static boolean matches(JsonElement link, String site, String rsn) {
        JsonObject fields = link.getAsJsonObject();
        return site.equals(fields.get("site").getAsString())
            && rsn.equalsIgnoreCase(fields.get("rsn").getAsString());
    }

    private void write(JsonArray links) throws IOException {
        JsonObject data = new JsonObject();
        data.add("links", links);
        file.getParent().createDirectories();
        Filepath temp = file.getParent().createTempFile("device-", ".tmp");
        try {
            temp.write(gson.toJson(data));
            temp.moveTo(file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            temp.deleteIfExists();
        }
    }
}
