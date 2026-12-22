package gg.assimilate;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.util.concurrent.TimeUnit;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/** JSON requests to one clan site. Blocks, so it must stay off the client and Swing threads. */
final class ApiClient {
    private static final String LINK_PATH = "/api/plugin/link";
    private static final MediaType JSON = MediaType.parse("application/json");
    private static final String USER_AGENT = "RuneLite assimilate-clan (https://github.com/ewagsjr/assimilate-clan)";
    private static final int MAX_ERROR_LENGTH = 240;
    private static final int REQUEST_SECONDS = 15;
    private static final int UPLOAD_SECONDS = 60;

    private final OkHttpClient http;
    private final Gson gson;
    private final HttpUrl site;
    private final String token;

    ApiClient(OkHttpClient http, Gson gson, String siteUrl, String token) {
        this(http, gson, parseSite(siteUrl), token);
    }

    /** Skips the HTTPS check, so tests can use a local server. */
    ApiClient(OkHttpClient http, Gson gson, HttpUrl site, String token) {
        // A redirect could carry the token to another server.
        this.http = http.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .callTimeout(REQUEST_SECONDS, TimeUnit.SECONDS)
            .build();
        this.gson = gson;
        this.site = site;
        this.token = token;
    }

    /** Connection problems, rate limits and server errors are worth retrying. Rejected requests are not. */
    static boolean isTemporary(IOException e) {
        if (!(e instanceof ApiException)) {
            return true;
        }
        int status = ((ApiException) e).status;
        return status == 429 || status >= 500;
    }

    /** Sends a GET, or a POST if there is a body. */
    JsonObject request(String path, Object body) throws IOException {
        return send(http, path, body);
    }

    /** Sends a POST that can hold a screenshot, with time for slow connections. */
    JsonObject upload(String path, JsonObject body) throws IOException {
        OkHttpClient patient = http.newBuilder().callTimeout(UPLOAD_SECONDS, TimeUnit.SECONDS).build();
        return send(patient, path, body);
    }

    private JsonObject send(OkHttpClient client, String path, Object body) throws IOException {
        if (!path.startsWith("/api/plugin/") || path.contains("..")) {
            throw new IllegalArgumentException("Unknown API path.");
        }
        Request.Builder request = new Request.Builder().url(site.resolve(path)).header("User-Agent", USER_AGENT);
        if (!token.isEmpty() && !path.equals(LINK_PATH)) {
            request.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            request.post(RequestBody.create(JSON, gson.toJson(body)));
        }
        try (Response response = client.newCall(request.build()).execute()) {
            String text = response.body() == null ? "" : response.body().string();
            if (!response.isSuccessful()) {
                throw new ApiException(response.code(), errorMessage(text));
            }
            return parse(text);
        }
    }

    private JsonObject parse(String text) throws IOException {
        try {
            JsonObject result = gson.fromJson(text, JsonObject.class);
            if (result == null) {
                throw new IOException("Empty clan response.");
            }
            return result;
        } catch (JsonParseException e) {
            throw new IOException("Invalid clan response.", e);
        }
    }

    /** The site's own explanation, or null if there is none that is safe to show. */
    private String errorMessage(String text) {
        try {
            JsonObject error = gson.fromJson(text, JsonObject.class);
            String message = error == null ? "" : Json.string(error, "error");
            boolean safe = !message.isEmpty() && message.length() <= MAX_ERROR_LENGTH
                && !message.contains("://") && !message.contains("@") && !message.contains("\\");
            return safe ? message : null;
        } catch (RuntimeException e) {
            return null; // not JSON, such as a proxy's error page
        }
    }

    private static HttpUrl parseSite(String siteUrl) {
        HttpUrl site = HttpUrl.parse(siteUrl);
        boolean plainHttpsSite = site != null && site.isHttps()
            && site.username().isEmpty() && site.password().isEmpty()
            && site.encodedPath().equals("/") && site.query() == null && site.fragment() == null;
        if (!plainHttpsSite) {
            throw new IllegalArgumentException("Use an HTTPS site address without a path.");
        }
        return site;
    }

    static final class ApiException extends IOException {
        final int status;

        ApiException(int status, String detail) {
            super(message(status, detail));
            this.status = status;
        }

        private static String message(int status, String detail) {
            if (status == 401) {
                return "Link RuneLite again from your account.";
            }
            if (status == 429) {
                return "Slow down and try again in a minute.";
            }
            return detail != null ? detail : "The clan site could not save that. Try again soon.";
        }
    }
}
