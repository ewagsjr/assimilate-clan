package gg.assimilate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class EventDropSenderTest {
    private static final String COUNTED =
        "{\"events\":[{\"title\":\"Test Bingo\",\"points\":1}],\"needsScreenshot\":[]}";

    private final MockWebServer server = new MockWebServer();
    private final List<String> messages = new ArrayList<>();
    private EventDropSender sender;

    @Before
    public void setUp() throws Exception {
        server.start();
        sender = new EventDropSender(
            link -> new ApiClient(new OkHttpClient(), new Gson(), server.url("/"), link.token()));
    }

    @After
    public void tearDown() throws Exception {
        server.shutdown();
    }

    @Test
    public void countedDropNamesTheEvent() throws Exception {
        reply(200, COUNTED);
        sender.add(drop("iron-token", 100));
        assertTrue(sender.send(100));
        RecordedRequest request = server.takeRequest();
        assertEquals("/api/plugin/drops", request.getPath());
        assertEquals("Bearer iron-token", request.getHeader("Authorization"));
        JsonObject body = body(request);
        assertEquals("Cow", Json.string(body, "source"));
        assertEquals(1739, Json.number(body, "itemId"));
        assertEquals(100, Json.number(body, "ts"));
        assertFalse(body.has("screenshot"));
        assertEquals(List.of("Event drop: Cowhide (Test Bingo)"), messages);
    }

    @Test
    public void retryWaitsAndKeepsTheSameId() throws Exception {
        reply(503, "{}");
        reply(429, "{}");
        reply(200, COUNTED);
        sender.add(drop("iron-token", 100));
        assertFalse(sender.send(100));
        assertFalse(sender.send(104));
        assertEquals(1, server.getRequestCount());
        assertFalse(sender.send(105));
        assertFalse(sender.send(114));
        assertTrue(sender.send(115));
        String first = Json.string(body(server.takeRequest()), "dropId");
        server.takeRequest();
        assertEquals(first, Json.string(body(server.takeRequest()), "dropId"));
        assertEquals(1, messages.size());
    }

    @Test
    public void refusedDropDoesNotBlockTheNextOne() throws Exception {
        reply(401, "{}");
        reply(200, COUNTED);
        sender.add(drop("old-token", 100));
        sender.add(drop("new-token", 100));
        assertTrue(sender.send(100));
        server.takeRequest();
        assertEquals("Bearer new-token", server.takeRequest().getHeader("Authorization"));
        assertTrue(messages.get(0).startsWith("Event drop failed: Cowhide - "));
        assertEquals(2, messages.size());
    }

    @Test
    public void unmatchedDropIsQuietAndExpiredDropIsNot() {
        reply(200, "{\"events\":[],\"needsScreenshot\":[]}");
        sender.add(drop("iron-token", 100));
        assertFalse(sender.send(100));
        assertTrue(messages.isEmpty());

        sender.add(drop("iron-token", 100));
        assertFalse(sender.send(3_601));
        assertEquals(1, server.getRequestCount());
        assertEquals(1, messages.size());
    }

    @Test
    public void turningItOffForgetsWaitingDrops() {
        sender.add(drop("iron-token", 100));
        sender.clear();
        assertFalse(sender.send(100));
        assertEquals(0, server.getRequestCount());
    }

    private EventDrop drop(String token, long timestamp) {
        ClanLink link = new ClanLink("https://assimilate.gg", "Spec Iron", token);
        return new EventDrop(link, "Cow", 1739, "Cowhide", 1, timestamp, null, messages::add);
    }

    private void reply(int status, String body) {
        server.enqueue(new MockResponse().setResponseCode(status).setBody(body));
    }

    private static JsonObject body(RecordedRequest request) {
        return new Gson().fromJson(request.getBody().readUtf8(), JsonObject.class);
    }
}
