package com.studyplatform.ai;

import com.studyplatform.core.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

/**
 * Generation could not happen, and why — in words a student can act on.
 *
 * <p>Every provider failure used to become the same sentence, "AI service unavailable.
 * Please try again later.", and the web client added "vérifiez votre connexion" on top.
 * So a server whose AI account had run out of credit told students to check their own
 * internet connection and try again — advice that could never work, on the one feature
 * of an offline-first app that genuinely needs the network.
 *
 * <p>The failures are not alike, and the difference is whether retrying helps:
 *
 * <ul>
 *   <li>{@link Reason#BUSY} and {@link Reason#UNREACHABLE} are transient. Try again.</li>
 *   <li>{@link Reason#QUOTA_EXHAUSTED} and {@link Reason#NOT_CONFIGURED} are not. They
 *       last until someone acts on the server, and the message says so, so that nobody
 *       sits retrying.</li>
 *   <li>{@link Reason#REJECTED} is this request. A different one may well work.</li>
 * </ul>
 *
 * <p>Messages are French because they are shown verbatim — in the web task tray and
 * on mobile — to French-speaking students. None of them names the provider, a status
 * code or the account: what failed is the student's business, how it failed is not.
 */
public class AiUnavailableException extends ApiException {

    public enum Reason {
        NOT_CONFIGURED(HttpStatus.SERVICE_UNAVAILABLE,
                "La génération par IA n'est pas disponible sur ce serveur pour le moment. "
                        + "Inutile de réessayer : elle sera activée par l'administrateur."),

        QUOTA_EXHAUSTED(HttpStatus.SERVICE_UNAVAILABLE,
                "La génération par IA est suspendue : le service a atteint sa limite "
                        + "d'utilisation. Inutile de réessayer d'ici là — elle reprendra "
                        + "dès que la limite aura été rétablie."),

        BUSY(HttpStatus.SERVICE_UNAVAILABLE,
                "Le service d'IA est très sollicité en ce moment. "
                        + "Réessayez dans quelques minutes."),

        UNREACHABLE(HttpStatus.SERVICE_UNAVAILABLE,
                "Le serveur n'a pas pu joindre le service d'IA. "
                        + "Réessayez dans quelques minutes."),

        REJECTED(HttpStatus.BAD_GATEWAY,
                "Le service d'IA n'a pas pu traiter cette demande. "
                        + "Essayez de la formuler autrement, ou avec un document plus court.");

        private final HttpStatus status;
        private final String message;

        Reason(HttpStatus status, String message) {
            this.status = status;
            this.message = message;
        }

        /** Whether the same request, sent again shortly, has a fair chance of working. */
        public boolean isTransient() {
            return this == BUSY || this == UNREACHABLE;
        }
    }

    private final Reason reason;

    public AiUnavailableException(Reason reason) {
        super(reason.status, reason.message);
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }

    /**
     * Reads a provider's HTTP error into a reason.
     *
     * <p>Kept free of any client so it can be tested against the bodies the providers
     * actually send. Anthropic reports an exhausted balance as a 400
     * {@code invalid_request_error} whose message mentions the credit balance — the
     * status alone cannot tell it apart from a malformed request — so the body is read
     * too.
     *
     * <p>"Quota" on its own is deliberately not taken as exhaustion. Gemini answers a
     * per-minute rate limit with 429 {@code RESOURCE_EXHAUSTED} and the word "quota" in
     * the message, and that one clears in a minute; calling it exhausted would tell
     * students not to retry when retrying is exactly right. The account-level case is
     * the one that points at billing, so billing is what is matched.
     */
    public static Reason classify(HttpStatusCode status, String body) {
        int code = status.value();
        String text = body == null ? "" : body.toLowerCase();

        if (code == 401 || code == 403) {
            return Reason.NOT_CONFIGURED;
        }
        if (code == 402 || text.contains("credit balance") || text.contains("billing")) {
            return Reason.QUOTA_EXHAUSTED;
        }
        if (code == 429 || code == 529 || code >= 500) {
            return Reason.BUSY;
        }
        return Reason.REJECTED;
    }
}
