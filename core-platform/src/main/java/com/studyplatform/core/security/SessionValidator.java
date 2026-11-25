package com.studyplatform.core.security;

import com.studyplatform.core.entity.User;
import com.studyplatform.core.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * The one place that decides whether a token still speaks for someone.
 *
 * <p>Three places used to decide it separately — the HTTP filter, the WebSocket
 * handshake and the refresh endpoint — and each checked only the signature and expiry,
 * then looked the user up by the e-mail inside the token. That meant nothing could end
 * a session early: a changed password, a reset after a theft, a deleted account all left
 * every outstanding token working until it expired. And the WebSocket check never looked
 * at the token's type, so a week-long refresh token could open a chat connection.
 *
 * <p>A token is honoured only if it is genuine, unexpired, of the expected type, belongs
 * to an account that still exists and has not been deleted, and was issued no earlier
 * than that account's last credential change. The user is found by the id the token
 * was issued to, not by its e-mail, which an account can change.
 */
@Component
@RequiredArgsConstructor
public class SessionValidator {

    public static final String ACCESS = "access";
    public static final String REFRESH = "refresh";

    private final JwtTokenProvider tokens;
    private final UserRepository users;

    public Optional<User> resolve(String token, String expectedType) {
        if (token == null || !tokens.validateToken(token)) {
            return Optional.empty();
        }
        if (!expectedType.equals(tokens.getTokenType(token))) {
            return Optional.empty();
        }

        UUID userId;
        try {
            userId = tokens.getUserIdFromToken(token);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
        Instant issuedAt = tokens.getIssuedAt(token);

        return users.findById(userId)
                .filter(u -> !u.isDeleted())
                .filter(u -> u.getCredentialsChangedAt() == null
                        || !issuedAt.isBefore(u.getCredentialsChangedAt()));
    }
}
