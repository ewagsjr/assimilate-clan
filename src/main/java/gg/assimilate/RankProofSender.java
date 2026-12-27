package gg.assimilate;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/** Sends a rank proof when it differs from the last one. Used on the worker thread. Times are in epoch seconds. */
final class RankProofSender {
    private static final long FIRST_RETRY = 5;
    private static final long MAX_RETRY = 300;

    private final Function<ClanLink, ApiClient> clients;
    /** The last proof the site answered, for each link used since the plugin started. */
    private final Map<String, RankProof> answered = new HashMap<>();
    private ClanLink link = ClanLink.NONE;
    private RankProof waiting;
    private long nextSend;
    private int failures;

    RankProofSender(Function<ClanLink, ApiClient> clients) {
        this.clients = clients;
    }

    /** Replaces anything still waiting, because a proof always holds everything known. */
    void update(ClanLink owner, RankProof proof) {
        link = owner;
        waiting = proof.equals(answered.get(key(owner))) ? null : proof;
    }

    void clear() {
        waiting = null;
        nextSend = 0;
        failures = 0;
    }

    /**
     * Sends what is waiting for this link, if it is due. True if the site saved it.
     * Throws only when the site no longer accepts the link.
     */
    boolean send(ClanLink current, long now) throws IOException {
        if (waiting == null || link != current || now < nextSend) {
            return false;
        }
        boolean saved = false;
        try {
            clients.apply(link).request("/api/plugin/rank-proof", waiting.toJson());
            saved = true;
        } catch (ApiClient.ApiException e) {
            if (e.status == 401) {
                clear();
                throw e;
            }
            if (ApiClient.isTemporary(e)) {
                retryLater(now);
                return false;
            }
            // Refused, or 404 from a site without this feature. Asking again before something changes won't help.
        } catch (IOException e) {
            retryLater(now);
            return false;
        }
        answered.put(key(link), waiting);
        clear();
        return saved;
    }

    private void retryLater(long now) {
        nextSend = now + Math.min(MAX_RETRY, FIRST_RETRY << Math.min(6, failures));
        failures++;
    }

    /** Linking again gives a new token, so the new link gets the proof too. */
    private static String key(ClanLink link) {
        return link.site + "|" + link.character + "|" + link.token();
    }
}
