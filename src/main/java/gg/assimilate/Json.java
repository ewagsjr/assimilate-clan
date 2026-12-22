package gg.assimilate;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/** Reads from the clan site's JSON that treat a missing or null field as empty. */
final class Json {
    private Json() {
    }

    static String string(JsonObject object, String key) {
        return has(object, key) ? object.get(key).getAsString() : "";
    }

    static boolean flag(JsonObject object, String key) {
        return has(object, key) && object.get(key).getAsBoolean();
    }

    static long number(JsonObject object, String key) {
        return has(object, key) ? object.get(key).getAsLong() : 0;
    }

    static JsonArray array(JsonObject object, String key) {
        return object.has(key) && object.get(key).isJsonArray() ? object.getAsJsonArray(key) : new JsonArray();
    }

    static JsonObject object(JsonObject object, String key) {
        return object.has(key) && object.get(key).isJsonObject() ? object.getAsJsonObject(key) : new JsonObject();
    }

    private static boolean has(JsonObject object, String key) {
        return object.has(key) && !object.get(key).isJsonNull();
    }
}
