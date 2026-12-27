package gg.assimilate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.google.gson.Gson;
import java.util.EnumSet;
import java.util.Set;
import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class RankProofSenderTest {
    private static final RankProof RADIANT = new RankProof(null, Set.of(GearProof.RADIANT));

    private final MockWebServer server = new MockWebServer();
    private final FakeGame game = new FakeGame();
    private final ClanLink iron = new ClanLink("https://assimilate.gg", "Spec Iron", "iron-token");
    private RankProofSender sender;

    @Before
    public void setUp() throws Exception {
        server.start();
        sender = new RankProofSender(
            link -> new ApiClient(new OkHttpClient(), new Gson(), server.url("/"), link.token()));
    }

    @After
    public void tearDown() throws Exception {
        server.shutdown();
    }

    @Test
    public void sendsOnlyTheResultsWithTheCharactersOwnLink() throws Exception {
        game.loadThresholds();
        reply(200);
        sender.update(iron, new RankProof(CombatProgress.read(game.client), EnumSet.allOf(GearProof.class)));
        sender.send(iron, 100);
        RecordedRequest request = server.takeRequest();
        assertEquals("POST", request.getMethod());
        assertEquals("/api/plugin/rank-proof", request.getPath());
        assertEquals("Bearer iron-token", request.getHeader("Authorization"));
        assertEquals("{\"combat\":{\"tier\":\"none\",\"awakened\":{\"duke\":false,\"leviathan\":false,"
            + "\"vardorvis\":false,\"whisperer\":false}},\"radiant\":true,\"blorva\":true}",
            request.getBody().readUtf8());
    }

    @Test
    public void theSameProofIsNeverRepeated() throws Exception {
        reply(200);
        reply(200);
        sender.update(iron, RADIANT);
        sender.send(iron, 100);
        sender.send(iron, 1_000);
        ClanLink nextLogin = new ClanLink(iron.site, iron.character, "iron-token");
        sender.update(nextLogin, new RankProof(null, Set.of(GearProof.RADIANT)));
        sender.send(nextLogin, 2_000);
        assertEquals(1, server.getRequestCount());

        ClanLink linkedAgain = new ClanLink(iron.site, iron.character, "new-token");
        sender.update(linkedAgain, RADIANT);
        sender.send(linkedAgain, 3_000);
        assertEquals(2, server.getRequestCount());
    }

    @Test
    public void sitesWithoutTheFeatureAreNotAskedAgain() throws Exception {
        reply(404);
        sender.update(iron, RADIANT);
        sender.send(iron, 100); // must not throw, since that would show an error
        sender.send(iron, 10_000);
        assertEquals(1, server.getRequestCount());
    }

    @Test
    public void temporaryProblemsAreRetriedLater() throws Exception {
        reply(503);
        reply(429);
        reply(200);
        sender.update(iron, RADIANT);
        sender.send(iron, 100);
        sender.send(iron, 104);
        assertEquals(1, server.getRequestCount());
        sender.send(iron, 105);
        sender.send(iron, 114);
        assertEquals(2, server.getRequestCount());
        sender.send(iron, 115);
        sender.send(iron, 10_000);
        assertEquals(3, server.getRequestCount());
    }

    @Test
    public void revokedLinkIsReported() {
        reply(401);
        sender.update(iron, RADIANT);
        ApiClient.ApiException e = assertThrows(ApiClient.ApiException.class, () -> sender.send(iron, 100));
        assertEquals(401, e.status);
    }

    @Test
    public void anotherCharactersLinkIsNeverUsed() throws Exception {
        sender.update(iron, RADIANT);
        sender.send(new ClanLink(iron.site, "Spec Main", "main-token"), 100);
        assertEquals(0, server.getRequestCount());
    }

    private void reply(int status) {
        server.enqueue(new MockResponse().setResponseCode(status).setBody("{}"));
    }
}
