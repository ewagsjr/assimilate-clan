package gg.assimilate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class ApiClientTest {
    private static final String STATE = "/api/plugin/state";

    private final MockWebServer server = new MockWebServer();
    private ApiClient api;

    @Before
    public void setUp() throws Exception {
        server.start();
        api = new ApiClient(new OkHttpClient(), new Gson(), server.url("/"), "device-secret");
    }

    @After
    public void tearDown() throws Exception {
        server.shutdown();
    }

    @Test
    public void requestsCarryTheLinkToken() throws Exception {
        server.enqueue(new MockResponse().setBody("{\"events\":[]}"));
        assertTrue(api.request(STATE, null).has("events"));
        RecordedRequest request = server.takeRequest();
        assertEquals("Bearer device-secret", request.getHeader("Authorization"));
        assertEquals("GET", request.getMethod());
        assertTrue(request.getHeader("User-Agent").contains("github.com/ewagsjr/assimilate-clan"));
    }

    @Test
    public void linkingDoesNotSendAnOldToken() throws Exception {
        server.enqueue(new MockResponse().setBody("{\"token\":\"new-token\"}"));
        api.request("/api/plugin/link", Map.of("code", "ABC234"));
        RecordedRequest request = server.takeRequest();
        assertNull(request.getHeader("Authorization"));
        assertEquals("{\"code\":\"ABC234\"}", request.getBody().readUtf8());
    }

    @Test
    public void errorsKeepTheirStatusAndHideTheToken() {
        for (int status : new int[]{401, 429, 500}) {
            server.enqueue(new MockResponse().setResponseCode(status));
            ApiClient.ApiException error = failure(STATE);
            assertEquals(status, error.status);
            assertFalse(error.getMessage().contains("device-secret"));
        }
    }

    @Test
    public void redirectsAreNotFollowed() {
        server.enqueue(new MockResponse().setResponseCode(302).setHeader("Location", server.url("/stolen")));
        assertEquals(302, failure(STATE).status);
        assertEquals(1, server.getRequestCount());
    }

    @Test
    public void onlySafeErrorTextIsShown() {
        server.enqueue(new MockResponse().setResponseCode(400).setBody("{\"error\":\"No seats left.\"}"));
        assertEquals("No seats left.", failure("/api/plugin/lfg/join").getMessage());
        for (String body : List.of("{\"error\":\"See https://example.com\"}", "{\"error\":{}}", "<html>", "")) {
            server.enqueue(new MockResponse().setResponseCode(400).setBody(body));
            assertEquals(body, "The clan site could not save that. Try again soon.", failure(STATE).getMessage());
        }
    }

    @Test
    public void unreadableResponsesAreErrors() {
        for (String body : List.of("<html>failure", "")) {
            server.enqueue(new MockResponse().setBody(body));
            assertThrows(body, IOException.class, () -> api.request(STATE, null));
        }
    }

    @Test
    public void siteMustBePlainHttps() {
        for (String url : List.of("http://assimilate.gg", "https://name:password@assimilate.gg",
            "https://assimilate.gg/path", "https://assimilate.gg/?secret=x", "not a url")) {
            assertThrows(url, IllegalArgumentException.class,
                () -> new ApiClient(new OkHttpClient(), new Gson(), url, ""));
        }
    }

    private ApiClient.ApiException failure(String path) {
        return assertThrows(ApiClient.ApiException.class, () -> api.request(path, new JsonObject()));
    }
}
