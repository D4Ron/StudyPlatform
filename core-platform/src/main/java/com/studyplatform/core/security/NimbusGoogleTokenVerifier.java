package com.studyplatform.core.security;

import com.studyplatform.core.exception.ApiException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Verifies a Google ID token against Google's published keys.
 *
 * <p>Deliberately not hand-rolled. Fetching a JWKS, caching it, and rotating when Google
 * rotates is security-critical plumbing that is easy to write and hard to write
 * correctly; Nimbus already does it, refreshes on an unknown key id, and validates the
 * signature and expiry for us. What remains is the part only this application knows:
 * which issuers and which audiences are acceptable.
 *
 * <p><strong>The audience check is the one that matters.</strong> Without it any token
 * Google ever issued — including one minted for an entirely unrelated app the user
 * happens to have signed into — would be accepted here, and that app's operator could
 * sign in as any of their users on this platform.
 */
@Component
@Slf4j
public class NimbusGoogleTokenVerifier implements GoogleTokenVerifier {

    private static final String JWK_SET_URI = "https://www.googleapis.com/oauth2/v3/certs";

    /** Google issues both spellings and treats them as equivalent. */
    private static final Set<String> VALID_ISSUERS =
            Set.of("accounts.google.com", "https://accounts.google.com");

    /**
     * Every client id that may sign in here: the web client, the Android client, and
     * later the iOS one. Each platform gets its own, and a token carries the id of the
     * client that requested it.
     */
    private final Set<String> allowedAudiences;

    private volatile JwtDecoder decoder;

    public NimbusGoogleTokenVerifier(
            @Value("${app.google.client-id:}") String webClientId,
            @Value("${app.google.android-client-id:}") String androidClientId,
            @Value("${app.google.ios-client-id:}") String iosClientId) {

        this.allowedAudiences = Arrays.stream(
                        new String[]{webClientId, androidClientId, iosClientId})
                .filter(id -> id != null && !id.isBlank())
                .collect(Collectors.toUnmodifiableSet());

        if (allowedAudiences.isEmpty()) {
            log.info("Google sign-in is not configured — no client ids are set.");
        } else {
            log.info("Google sign-in accepts {} client id(s)", allowedAudiences.size());
        }
    }

    @Override
    public boolean isConfigured() {
        return !allowedAudiences.isEmpty();
    }

    @Override
    public GoogleIdentity verify(String idToken) {
        if (!isConfigured()) {
            throw ApiException.badRequest("Google sign-in is not available on this server.");
        }

        Jwt jwt;
        try {
            jwt = decoder().decode(idToken);
        } catch (JwtException e) {
            // Signature, expiry, or a malformed token. The reason is deliberately not
            // echoed back: it tells an attacker which of their guesses was closest.
            log.warn("Rejected a Google ID token: {}", e.getMessage());
            throw ApiException.unauthorized("That Google sign-in could not be verified.");
        }

        if (!VALID_ISSUERS.contains(jwt.getIssuer() == null ? "" : jwt.getIssuer().toString())) {
            log.warn("Rejected a Google ID token with issuer '{}'", jwt.getIssuer());
            throw ApiException.unauthorized("That Google sign-in could not be verified.");
        }

        List<String> audience = jwt.getAudience();
        if (audience == null || audience.stream().noneMatch(allowedAudiences::contains)) {
            // A validly signed Google token that was issued to a different application.
            log.warn("Rejected a Google ID token issued to {}", audience);
            throw ApiException.unauthorized("That Google sign-in could not be verified.");
        }

        String subject = jwt.getSubject();
        String email = jwt.getClaimAsString("email");
        if (subject == null || subject.isBlank() || email == null || email.isBlank()) {
            throw ApiException.unauthorized("That Google account did not share an email address.");
        }

        return new GoogleIdentity(
                subject,
                email.toLowerCase().trim(),
                Boolean.TRUE.equals(jwt.getClaim("email_verified")),
                jwt.getClaimAsString("given_name"),
                jwt.getClaimAsString("family_name"));
    }

    /**
     * Built on first use rather than at startup.
     *
     * <p>Constructing it eagerly would reach out to Google while the context is coming
     * up, which turns a network blip into a deployment that will not boot — and would
     * make every test that loads the context depend on the open internet.
     */
    private JwtDecoder decoder() {
        JwtDecoder local = decoder;
        if (local == null) {
            synchronized (this) {
                local = decoder;
                if (local == null) {
                    local = NimbusJwtDecoder.withJwkSetUri(JWK_SET_URI).build();
                    decoder = local;
                }
            }
        }
        return local;
    }
}
