package com.studyplatform.core.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;

@Component
public class JwtTokenProvider {

    private static final Logger log = LoggerFactory.getLogger(JwtTokenProvider.class);

    /** HMAC-SHA256 refuses anything shorter, and it is right to. */
    private static final int MIN_SECRET_BYTES = 32;

    /**
     * Where a generated development key is kept, so restarting the API does not
     * invalidate every token issued before it. Git-ignored, per-machine, and never
     * created when a real secret is configured.
     */
    private static final Path DEV_KEY_FILE = Path.of(".edunova-dev-jwt-key");

    /** The value this property used to default to. Still treated as "unset". */
    private static final String LEGACY_PLACEHOLDER = "change-me-in-production";

    private final SecretKey key;
    private final long accessExpirationMs;
    private final long refreshExpirationMs;

    public JwtTokenProvider(
            @Value("${app.jwt.secret:}") String secret,
            @Value("${app.jwt.expiration-ms}") long accessExpirationMs,
            @Value("${app.jwt.refresh-expiration-ms}") long refreshExpirationMs) {
        this.key = resolveKey(secret);
        this.accessExpirationMs = accessExpirationMs;
        this.refreshExpirationMs = refreshExpirationMs;
    }

    /**
     * Turns the configured secret into a signing key, or supplies a development one.
     *
     * A secret that is set but too short fails startup rather than being stretched:
     * silently accepting a weak key is how a deployment ends up signing tokens with
     * something guessable. A secret that is <em>not</em> set is a different situation —
     * that is a laptop, and refusing to start there would mean nobody can run the
     * project without first inventing a value.
     */
    private static SecretKey resolveKey(String secret) {
        String configured = secret == null ? "" : secret.trim();
        if (configured.isEmpty() || LEGACY_PLACEHOLDER.equals(configured)) {
            return developmentKey();
        }
        byte[] bytes = configured.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "JWT_SECRET is " + bytes.length + " bytes; HMAC-SHA256 requires at least "
                            + MIN_SECRET_BYTES + ". Generate one with: openssl rand -base64 48");
        }
        return Keys.hmacShaKeyFor(bytes);
    }

    /**
     * A key for a machine with no JWT_SECRET: reused from disk if it is there, freshly
     * random if it is not. Nothing secret is committed, and no default key is shared
     * between installations — a fixed development secret in source control is one that
     * eventually signs tokens in production.
     */
    private static SecretKey developmentKey() {
        byte[] bytes = readDevKey();
        if (bytes == null) {
            bytes = new byte[48];
            new SecureRandom().nextBytes(bytes);
            writeDevKey(bytes);
        }
        log.warn("JWT_SECRET is not set — signing with a machine-local development key ({}). "
                + "Set JWT_SECRET in every deployed environment.", DEV_KEY_FILE.toAbsolutePath());
        return Keys.hmacShaKeyFor(bytes);
    }

    private static byte[] readDevKey() {
        try {
            if (!Files.isRegularFile(DEV_KEY_FILE)) {
                return null;
            }
            byte[] bytes = Base64.getDecoder().decode(Files.readString(DEV_KEY_FILE).trim());
            return bytes.length >= MIN_SECRET_BYTES ? bytes : null;
        } catch (IOException | IllegalArgumentException e) {
            // Unreadable or corrupt: generate a new one rather than fail to start.
            return null;
        }
    }

    private static void writeDevKey(byte[] bytes) {
        try {
            Files.writeString(DEV_KEY_FILE, Base64.getEncoder().encodeToString(bytes));
        } catch (IOException e) {
            // A read-only working directory is fine; the key just does not survive a
            // restart, which only costs a re-login on a development machine.
            log.debug("Could not persist the development JWT key: {}", e.getMessage());
        }
    }

    public String generateAccessToken(UUID userId, String email) {
        return buildToken(userId, email, accessExpirationMs, "access");
    }

    public String generateRefreshToken(UUID userId, String email) {
        return buildToken(userId, email, refreshExpirationMs, "refresh");
    }

    private String buildToken(UUID userId, String email, long expirationMs, String type) {
        Date now = new Date();
        return Jwts.builder()
                .subject(userId.toString())
                .claim("email", email)
                .claim("type", type)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expirationMs))
                .signWith(key)
                .compact();
    }

    public UUID getUserIdFromToken(String token) {
        return UUID.fromString(getClaims(token).getSubject());
    }

    public String getEmailFromToken(String token) {
        return getClaims(token).get("email", String.class);
    }

    public String getTokenType(String token) {
        return getClaims(token).get("type", String.class);
    }

    public java.time.Instant getIssuedAt(String token) {
        java.util.Date issued = getClaims(token).getIssuedAt();
        return issued == null ? java.time.Instant.EPOCH : issued.toInstant();
    }

    public boolean validateToken(String token) {
        try {
            getClaims(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    private Claims getClaims(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
