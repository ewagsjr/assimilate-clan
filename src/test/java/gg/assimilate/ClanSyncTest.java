package gg.assimilate;

import static gg.assimilate.SwingQueries.hasLabel;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;
import net.runelite.client.util.Filepath;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Runs the real background thread against canned responses. Nothing reaches the network. */
public class ClanSyncTest {
    private static final String SITE = "https://assimilate.gg";
    private static final String IRON_STATE = "{\"me\":{\"rsn\":\"Spec Iron\",\"rank\":{\"label\":\"Member\"}}}";

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();
    private final List<String> requests = Collections.synchronizedList(new ArrayList<>());
    private final Queue<Response.Builder> responses = new ArrayDeque<>();
    private final GameSession session = new GameSession();
    private boolean sharesRankProof;
    private Runnable duringRequest = () -> {
    };
    private CredentialStore saved;
    private ClanPanel panel;
    private ClanSync sync;

    @Before
    public void setUp() throws Exception {
        Path directory = folder.getRoot().toPath();
        Filepath file = Filepath.Unchecked.getRooted(directory).join("device.json");
        AssimilateConfig config = new AssimilateConfig() {
            @Override
            public boolean drops() {
                return true;
            }

            @Override
            public boolean rankProof() {
                return sharesRankProof;
            }
        };
        OkHttpClient http = new OkHttpClient.Builder().addInterceptor(chain -> respond(chain.request())).build();
        saved = new CredentialStore(file, new Gson());
        SwingUtilities.invokeAndWait(() -> panel = new ClanPanel(new RecordingActions(), config));
        sync = new ClanSync(session, config, panel, http, new Gson(), null, () -> file);
    }

    @After
    public void tearDown() {
        sync.stop();
    }

    @Test
    public void unlinkedCharacterSendsNothing() throws Exception {
        logIn("Spec Main");
        sync.report(drop());
        check();
        assertTrue(requests.isEmpty());
        assertTrue(hasLabel(panel, "Spec Main isn't linked yet"));
    }

    @Test
    public void reportsUseTheLoggedInCharactersOwnLink() throws Exception {
        saved.save(SITE, "iron-token", "Spec Iron");
        saved.save(SITE, "main-token", "Spec Main");
        logIn("Spec Main");
        sync.report(drop());
        reply(200, "{}");
        check();
        assertEquals(List.of("POST /api/plugin/feed main-token"), requests);
    }

    @Test
    public void openPanelLoadsTheAccount() throws Exception {
        saved.save(SITE, "iron-token", "Spec Iron");
        SwingUtilities.invokeAndWait(panel::onActivate);
        logIn("Spec Iron");
        reply(200, IRON_STATE);
        check();
        assertEquals(List.of("GET /api/plugin/state iron-token"), requests);
        assertTrue(hasLabel(panel, "Spec Iron · Member"));
    }

    @Test
    public void rankProofNeedsTheOptionAndItsOwnCharacter() throws Exception {
        saved.save(SITE, "iron-token", "Spec Iron");
        saved.save(SITE, "main-token", "Spec Main");
        logIn("Spec Iron");
        check();
        ClanLink iron = sync.currentLink();
        sync.submitRankProof(iron, new RankProof(null, Set.of(GearProof.RADIANT)));
        settle();
        assertTrue("The option is off", requests.isEmpty());

        sharesRankProof = true;
        logIn("Spec Main");
        sync.submitRankProof(iron, new RankProof(null, Set.of(GearProof.RADIANT)));
        check();
        assertTrue("Playing someone else", requests.isEmpty());
    }

    @Test
    public void siteWithoutRankProofStaysQuiet() throws Exception {
        saved.save(SITE, "iron-token", "Spec Iron");
        sharesRankProof = true;
        SwingUtilities.invokeAndWait(panel::onActivate);
        logIn("Spec Iron");
        reply(200, IRON_STATE);
        check();
        reply(404, "{\"error\":\"Not found\"}");
        sync.submitRankProof(sync.currentLink(), new RankProof(null, Set.of(GearProof.RADIANT)));
        check();
        check();
        assertEquals(List.of("GET /api/plugin/state iron-token", "POST /api/plugin/rank-proof iron-token"), requests);
        assertTrue(hasLabel(panel, "Spec Iron · Member"));
        assertFalse(hasLabel(panel, "Not found"));
    }

    @Test
    public void savedRankProofReloadsTheAccountOnce() throws Exception {
        saved.save(SITE, "iron-token", "Spec Iron");
        sharesRankProof = true;
        SwingUtilities.invokeAndWait(panel::onActivate);
        logIn("Spec Iron");
        reply(200, IRON_STATE);
        check();
        reply(200, "{}");
        reply(200, IRON_STATE);
        sync.submitRankProof(sync.currentLink(), new RankProof(null, Set.of(GearProof.RADIANT)));
        check();
        check();
        assertEquals(List.of("GET /api/plugin/state iron-token", "POST /api/plugin/rank-proof iron-token",
            "GET /api/plugin/state iron-token"), requests);
    }

    @Test
    public void savedCollectionLogReloadsTheAccountOnce() throws Exception {
        saved.save(SITE, "iron-token", "Spec Iron");
        SwingUtilities.invokeAndWait(panel::onActivate);
        logIn("Spec Iron");
        reply(200, IRON_STATE);
        check();
        reply(200, IRON_STATE);
        sync.reloadAccount();
        check();
        check();
        assertEquals(List.of("GET /api/plugin/state iron-token", "GET /api/plugin/state iron-token"), requests);
    }

    @Test
    public void refreshButtonsShareOneLimit() throws Exception {
        saved.save(SITE, "iron-token", "Spec Iron");
        logIn("Spec Iron");
        reply(200, IRON_STATE);
        sync.refreshDrops();
        settle();
        assertEquals(List.of("GET /api/plugin/state iron-token"), requests);
        assertTrue(hasLabel(panel, "Updated."));

        SwingUtilities.invokeAndWait(sync::refreshGroups);
        settle();
        assertEquals(1, requests.size());
        assertTrue(hasLabel(panel, "Try again shortly."));
    }

    @Test
    public void lateResponseIsDroppedAfterSwitchingCharacters() throws Exception {
        saved.save(SITE, "iron-token", "Spec Iron");
        SwingUtilities.invokeAndWait(panel::onActivate);
        logIn("Spec Iron");
        duringRequest = () -> logIn("Spec Main");
        reply(200, IRON_STATE);
        check();
        assertEquals(1, requests.size());
        assertFalse(hasLabel(panel, "Spec Iron · Member"));
    }

    @Test
    public void revokedLinkRemovesOnlyThatCharacter() throws Exception {
        saved.save(SITE, "iron-token", "Spec Iron");
        saved.save(SITE, "main-token", "Spec Main");
        logIn("Spec Iron");
        sync.report(drop());
        reply(401, "{}");
        check();
        assertEquals("", saved.token(SITE, "Spec Iron"));
        assertEquals("main-token", saved.token(SITE, "Spec Main"));
        assertTrue(hasLabel(panel, "Link RuneLite again from your account."));
    }

    @Test
    public void linkingSavesTheCharacterAndLoadsIt() throws Exception {
        logIn("Spec Iron");
        reply(200, "{\"token\":\"new-token\"}");
        reply(200, IRON_STATE);
        List<String> errors = new ArrayList<>();
        sync.linkCharacter("ABC234", errors::add);
        settle();
        assertEquals(List.of("POST /api/plugin/link null", "GET /api/plugin/state new-token"), requests);
        assertEquals("new-token", saved.token(SITE, "Spec Iron"));
        assertTrue(errors.isEmpty());
        assertTrue(hasLabel(panel, "Spec Iron · Member"));
    }

    @Test
    public void launcherPreviewNeedsTheSameLinkedCharacter() throws Exception {
        saved.save(SITE, "iron-token", "Spec Iron");
        session.setLauncherCharacter("Spec Main");
        check();
        assertTrue(requests.isEmpty());

        session.setLauncherCharacter("spec iron");
        session.startNewEpoch();
        reply(200, IRON_STATE);
        check();
        assertTrue(hasLabel(panel, "Spec Iron · Log in to interact"));

        session.startNewEpoch();
        SwingUtilities.invokeAndWait(panel::showWaitingForLogin);
        reply(200, "{\"me\":{\"rsn\":\"Someone Else\"}}");
        check();
        assertTrue(hasLabel(panel, "Waiting for login"));
    }

    private void logIn(String character) {
        session.setLoggedIn(true);
        session.setCharacter(character);
        session.startNewEpoch();
    }

    private void check() throws Exception {
        sync.checkNow();
        settle();
    }

    /** Waits for the background thread, then for the panel updates it queued. */
    private void settle() throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        assertTrue(sync.submit(done::countDown));
        assertTrue(done.await(5, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(() -> {
        });
    }

    private void reply(int status, String body) {
        responses.add(new Response.Builder()
            .protocol(Protocol.HTTP_1_1)
            .code(status)
            .message("test")
            .body(ResponseBody.create(MediaType.parse("application/json"), body)));
    }

    private Response respond(Request request) {
        String authorization = request.header("Authorization");
        requests.add(request.method() + " " + request.url().encodedPath() + " "
            + (authorization == null ? null : authorization.replace("Bearer ", "")));
        duringRequest.run();
        return responses.remove().request(request).build();
    }

    private static FeedEvent drop() {
        return new FeedEvent("drop", "Torva platelegs", 26382, 1, 380_000_000, "Nex", System.currentTimeMillis() / 1000);
    }
}
