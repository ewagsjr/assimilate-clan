package gg.assimilate;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.time.Instant;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.swing.SwingUtilities;
import net.runelite.client.Notifier;
import net.runelite.client.util.Filepath;
import okhttp3.OkHttpClient;

/**
 * Talks to the clan site. All disk and network work runs on one background thread, so requests never overlap
 * and never block the game.
 */
final class ClanSync {
    private static final long TICK_SECONDS = 5;
    private static final long POLL_SECONDS = 60;

    private final GameSession session;
    private final AssimilateConfig config;
    private final ClanPanel panel;
    private final OkHttpClient http;
    private final Gson gson;
    private final Notifier notifier;
    private final CredentialLocation credentialLocation;
    private final FeedQueue reports = new FeedQueue();
    private final EventDropSender eventDrops = new EventDropSender(this::client);
    private final RankProofSender rankProofs = new RankProofSender(this::client);
    private final RefreshLimit refreshLimit = new RefreshLimit();
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "assimilate-api");
        thread.setDaemon(true);
        return thread;
    });
    private ScheduledFuture<?> ticker;

    // Written on the worker thread only.
    private volatile ClanLink link = ClanLink.NONE;
    private volatile DropRules dropRules = DropRules.NONE;
    private CredentialStore credentials;
    private final Set<String> notifiedEvents = new HashSet<>();
    private long nextPoll;
    private int polledEpoch = -1;
    private long nextPreviewPoll;
    private int previewedEpoch = -1;
    private int notLinkedEpoch = -1;

    /** Resolved on the worker thread, because finding the plugin directory touches the disk. */
    interface CredentialLocation {
        Filepath get() throws IOException;
    }

    ClanSync(GameSession session, AssimilateConfig config, ClanPanel panel, OkHttpClient http, Gson gson,
             Notifier notifier, CredentialLocation credentialLocation) {
        this.session = session;
        this.config = config;
        this.panel = panel;
        this.http = http;
        this.gson = gson;
        this.notifier = notifier;
        this.credentialLocation = credentialLocation;
    }

    static String notLinkedMessage(String character) {
        return character + " isn't linked yet";
    }

    void start() {
        ticker = worker.scheduleWithFixedDelay(this::tick, 0, TICK_SECONDS, TimeUnit.SECONDS);
    }

    void stop() {
        if (ticker != null) {
            ticker.cancel(true);
        }
        worker.shutdownNow();
        reports.clear();
    }

    /** The current character's link. Safe to read from any thread. */
    ClanLink currentLink() {
        return link;
    }

    /** What counts for an event right now. Safe to read from any thread. */
    DropRules dropRules() {
        return dropRules;
    }

    /** Sent right away. It keeps its own link, so logging out does not lose it. */
    void submitDrop(EventDrop drop) {
        submit(() -> {
            eventDrops.add(drop);
            sendEventDrops();
        });
    }

    void submitRankProof(ClanLink owner, RankProof proof) {
        submit(() -> {
            rankProofs.update(owner, proof);
            sendRankProof();
        });
    }

    void report(FeedEvent event) {
        reports.add(event);
    }

    void clearReports() {
        reports.clear();
    }

    /** Checks the account now instead of waiting for the next tick. */
    void checkNow() {
        submit(this::tick);
    }

    /** Reloads the account on the next check, because the site's copy just changed. */
    void reloadAccount() {
        submit(() -> nextPoll = 0);
    }

    /** Runs a task on the worker thread. False if the plugin is shutting down. */
    boolean submit(Runnable task) {
        try {
            worker.execute(task);
            return true;
        } catch (RejectedExecutionException e) {
            return false;
        }
    }

    ApiClient client(ClanLink target) {
        return new ApiClient(http, gson, target.site, target.token());
    }

    void send(String path, JsonObject body) {
        int epoch = session.epoch();
        submit(() -> {
            try {
                if (!session.isCurrent(epoch) || !session.isLoggedIn()) {
                    return;
                }
                selectLink(session.character());
                if (!link.isLinked()) {
                    throw new IllegalArgumentException("Link this character first.");
                }
                client(link).request(path, body);
                if (path.endsWith("/snooze")) {
                    String eventId = path.split("/")[4];
                    notifiedEvents.removeIf(key -> key.startsWith(eventId + ":"));
                }
                refresh(epoch);
            } catch (Exception e) {
                showError(e);
            }
        });
    }

    void unlink() {
        int epoch = session.epoch();
        String character = session.character();
        submit(() -> {
            try {
                if (!session.isCurrent(epoch) || character.isEmpty()) {
                    return;
                }
                selectLink(character);
                if (link.isLinked()) {
                    client(link).request("/api/plugin/unlink", new JsonObject());
                    forgetLink();
                    onPanel(epoch, () -> panel.showNotLinked(character + " Unlinked"));
                }
            } catch (Exception e) {
                showError(e);
            }
        });
    }

    void linkCharacter(String code, Consumer<String> onResult) {
        LinkAttempt attempt = new LinkAttempt(session.epoch(), session.character(), siteUrl());
        if (!session.isLoggedIn() || attempt.character.isEmpty()) {
            onResult.accept("Log in before linking RuneLite.");
        } else if (code.isEmpty() || !code.equals(LinkForm.parseCode(code))) {
            onResult.accept("Enter a valid six-character link code.");
        } else if (!submit(() -> redeem(attempt, code, onResult))) {
            onResult.accept("Linking unavailable.");
        }
    }

    void refreshGroups() {
        refreshNow(panel::showGroupsStatus, state ->
            Json.flag(Json.object(state, "lfg"), "down") ? "Groups unavailable." : "Groups refreshed.");
    }

    void refreshDrops() {
        refreshNow(panel::showDropsStatus, state -> "Updated.");
    }

    /** Reloads the account for a refresh button, then shows how it went next to that button. */
    private void refreshNow(Consumer<String> showResult, Function<JsonObject, String> describe) {
        int epoch = session.epoch();
        String character = session.character();
        if (!session.isLoggedIn() || character.isEmpty()) {
            showResult.accept("Log in to refresh.");
        } else if (!refreshLimit.tryStart(System.nanoTime())) {
            showResult.accept("Try again shortly.");
        } else if (!submit(() -> refreshNow(epoch, character, showResult, describe))) {
            refreshLimit.finish(System.nanoTime());
            showResult.accept("Refresh unavailable.");
        }
    }

    private void tick() {
        try {
            if (session.isLoggedIn()) {
                syncCharacter();
            } else {
                previewLauncherCharacter();
            }
        } catch (Exception e) {
            showError(e);
        }
        sendEventDrops();
        sendRankProof();
    }

    /** Only sent while its own character is being played. */
    private void sendRankProof() {
        if (!SharingOption.RANK_PROOF.enabled(config)) {
            rankProofs.clear();
        } else if (session.isLoggedIn() && link.isLinked() && link.isFor(siteUrl(), session.character())) {
            try {
                if (rankProofs.send(link, Instant.now().getEpochSecond())) {
                    nextPoll = 0; // so the panel compares with the site's new copy
                }
            } catch (Exception e) {
                showError(e);
            }
        }
    }

    private void sendEventDrops() {
        if (!SharingOption.EVENT_DROPS.enabled(config)) {
            eventDrops.clear();
        } else if (eventDrops.send(Instant.now().getEpochSecond())) {
            nextPoll = 0; // a finished task stops counting, so load the new rules
        }
    }

    private void syncCharacter() throws IOException {
        int epoch = session.epoch();
        String character = session.character();
        if (character.isEmpty()) {
            return;
        }
        selectLink(character);
        if (!link.isLinked()) {
            reports.clear();
            if (notLinkedEpoch != epoch) {
                notLinkedEpoch = epoch;
                onPanel(epoch, () -> panel.showNotLinked(notLinkedMessage(character)));
            }
            return;
        }
        long now = Instant.now().getEpochSecond();
        boolean due = epoch != polledEpoch || now >= nextPoll;
        if (due && (panel.isOpen() || SharingOption.HOST_ALERTS.enabled(config)
            || SharingOption.EVENT_DROPS.enabled(config))) {
            polledEpoch = epoch;
            nextPoll = now + POLL_SECONDS;
            refresh(epoch);
        }
        if (session.isCurrent(epoch)) {
            sendReports(epoch, now);
        }
    }

    private void sendReports(int epoch, long now) throws IOException {
        List<FeedEvent> batch = reports.take(now);
        if (batch.isEmpty()) {
            return;
        }
        // Never send one character's activity with another character's link.
        if (!session.isCurrent(epoch)) {
            reports.failure(now, true);
            return;
        }
        batch.removeIf(event -> !SharingOption.reportEnabled(config, event.type));
        try {
            if (!batch.isEmpty()) {
                client(link).request("/api/plugin/feed", Collections.singletonMap("events", batch));
            }
            if (session.isCurrent(epoch)) {
                reports.success(now);
            }
        } catch (IOException e) {
            if (session.isCurrent(epoch)) {
                reports.failure(now, ApiClient.isTemporary(e));
            }
            throw e;
        }
    }

    /** Loads the account into the panel. Null if it no longer belongs to the character being played. */
    private JsonObject refresh(int epoch) throws IOException {
        JsonObject state = client(link).request("/api/plugin/state", null);
        if (!session.isCurrent(epoch)) {
            return null;
        }
        String character = session.character();
        if (!owner(state).equalsIgnoreCase(character)) {
            reports.clear();
            onPanel(epoch, () -> panel.showStatus(notLinkedMessage(character)));
            return null;
        }
        dropRules = DropRules.parse(state, link, Instant.now().getEpochSecond());
        if (SharingOption.HOST_ALERTS.enabled(config)) {
            notifyHost(state);
        }
        onPanel(epoch, () -> panel.showLinked(state));
        return state;
    }

    private void notifyHost(JsonObject state) {
        for (JsonElement element : Json.array(state, "hostAlerts")) {
            JsonObject event = element.getAsJsonObject();
            String key = Json.string(event, "id") + ":" + Json.string(event, "start");
            if (Json.number(event, "startedAt") == 0 && notifiedEvents.add(key)) {
                notifier.notify(Json.string(event, "title") + " · Time To Start");
            }
        }
    }

    private void refreshNow(int epoch, String character, Consumer<String> showResult,
                            Function<JsonObject, String> describe) {
        String result = "";
        try {
            if (session.isCurrent(epoch) && session.isLoggedIn()) {
                selectLink(character);
                if (!link.isLinked()) {
                    result = "Link this character first.";
                } else {
                    JsonObject state = refresh(epoch);
                    result = state == null ? "Refresh failed. Try again." : describe.apply(state);
                }
            }
        } catch (Exception e) {
            if (isUnauthorized(e) && session.isCurrent(epoch)) {
                showError(e);
            }
            result = "Refresh failed. Try again.";
        } finally {
            refreshLimit.finish(System.nanoTime());
            String message = result;
            SwingUtilities.invokeLater(() -> showResult.accept(session.isCurrent(epoch) ? message : ""));
        }
    }

    private void previewLauncherCharacter() {
        int epoch = session.epoch();
        String character = session.launcherCharacter();
        long now = Instant.now().getEpochSecond();
        if (character.isEmpty() || (epoch == previewedEpoch && now < nextPreviewPoll)) {
            return;
        }
        previewedEpoch = epoch;
        nextPreviewPoll = now + POLL_SECONDS;
        try {
            selectLink(character);
            if (session.isLoggedIn() || !session.isCurrent(epoch) || !link.isLinked()) {
                return;
            }
            JsonObject state = client(link).request("/api/plugin/state", null);
            if (owner(state).equalsIgnoreCase(character)) {
                onLoginScreen(epoch, () -> panel.showLoginPreview(state));
            }
        } catch (Exception e) {
            // The preview is optional. Any real problem is shown after login.
            onLoginScreen(epoch, panel::showWaitingForLogin);
        }
    }

    private void redeem(LinkAttempt attempt, String code, Consumer<String> onResult) {
        String message = "";
        boolean saved = false;
        try {
            if (!attempt.isCurrent()) {
                return;
            }
            selectLink(attempt.character);
            if (!attempt.isCurrent() || !attempt.site.equals(link.site)) {
                return;
            }
            JsonObject body = new JsonObject();
            body.addProperty("code", code);
            body.addProperty("rsn", attempt.character);
            String token = Json.string(client(link).request("/api/plugin/link", body), "token");
            if (!attempt.isCurrent()) {
                return;
            }
            if (token.isEmpty()) {
                throw new IOException("Missing device token.");
            }
            credentials.save(attempt.site, token, attempt.character);
            if (!attempt.isCurrent()) {
                return;
            }
            link = new ClanLink(attempt.site, attempt.character, token);
            nextPoll = 0;
            saved = true;
            refresh(attempt.epoch);
        } catch (Exception e) {
            if (saved) {
                message = "Linked. Clan state unavailable; retrying.";
            } else if (e instanceof ApiClient.ApiException) {
                message = e.getMessage();
            } else {
                message = "Could not link RuneLite. Get a new code and try again.";
            }
        } finally {
            String result = message;
            boolean linked = saved;
            SwingUtilities.invokeLater(() -> showLinkResult(attempt, linked, result, onResult));
        }
    }

    private void showLinkResult(LinkAttempt attempt, boolean linked, String message, Consumer<String> onResult) {
        if (!attempt.isCurrent()) {
            onResult.accept("");
        } else if (!linked) {
            onResult.accept(message);
        } else if (!message.isEmpty()) {
            panel.showStatus(message);
        }
    }

    /** Points {@link #link} at this character on the configured site, loading its saved token if needed. */
    private void selectLink(String character) throws IOException {
        if (credentials == null) {
            credentials = new CredentialStore(credentialLocation.get(), gson);
        }
        String site = siteUrl();
        if (!link.isFor(site, character)) {
            link = new ClanLink(site, character, credentials.token(site, character));
            nextPoll = 0;
            notifiedEvents.clear();
        }
    }

    private void forgetLink() {
        ClanLink old = link;
        link = old.withoutToken();
        reports.clear();
        notLinkedEpoch = session.epoch();
        try {
            credentials.remove(old.site, old.character);
        } catch (IOException e) {
            // The site no longer accepts this token, so a leftover copy is harmless.
        }
    }

    private void showError(Exception e) {
        boolean unauthorized = isUnauthorized(e);
        if (unauthorized) {
            forgetLink();
        }
        boolean readable = e instanceof ApiClient.ApiException || e instanceof IllegalArgumentException;
        String message = readable ? e.getMessage() : "Can't Reach The Clan Site. Retrying Soon.";
        onPanel(session.epoch(), () -> {
            if (unauthorized) {
                panel.showNotLinked(message);
            } else {
                panel.showStatus(message);
            }
        });
    }

    private void onPanel(int epoch, Runnable update) {
        SwingUtilities.invokeLater(() -> {
            if (session.isCurrent(epoch)) {
                update.run();
            }
        });
    }

    private void onLoginScreen(int epoch, Runnable update) {
        onPanel(epoch, () -> {
            if (!session.isLoggedIn()) {
                update.run();
            }
        });
    }

    private String siteUrl() {
        return config.siteUrl().trim();
    }

    private static String owner(JsonObject state) {
        return Json.string(Json.object(state, "me"), "rsn");
    }

    private static boolean isUnauthorized(Exception e) {
        return e instanceof ApiClient.ApiException && ((ApiClient.ApiException) e).status == 401;
    }

    /** The character and site a code was entered for. A result for anyone else is dropped. */
    private final class LinkAttempt {
        final int epoch;
        final String character;
        final String site;

        LinkAttempt(int epoch, String character, String site) {
            this.epoch = epoch;
            this.character = character;
            this.site = site;
        }

        boolean isCurrent() {
            return session.isCurrent(epoch) && session.isLoggedIn()
                && character.equalsIgnoreCase(session.character()) && site.equals(siteUrl());
        }
    }
}
