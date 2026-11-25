package com.studyplatform.core.websocket;

import com.studyplatform.core.security.SessionValidator;
import com.studyplatform.core.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Authenticates and authorises STOMP traffic.
 *
 * <p>The HTTP security chain permits {@code /ws/**} so the handshake can complete, which
 * means without this interceptor the socket is entirely anonymous. That is tolerable
 * for a broadcast topic like a group's Pomodoro timer, but not for the per-user topics
 * ({@code /topic/notifications/{userId}}, {@code /topic/jobs/{userId}}): any client
 * could subscribe to anyone's id and read their notifications and generated content.
 *
 * <p>Two rules are enforced:
 * <ul>
 *   <li><b>CONNECT</b> must carry a valid bearer token, which becomes the session's
 *       {@code Principal}. Message handlers use it instead of trusting a client-supplied
 *       sender id.</li>
 *   <li><b>SUBSCRIBE</b> to a user-scoped topic is only allowed for that user.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class WebSocketAuthInterceptor implements ChannelInterceptor {

    /** Topics that carry a single user's private data. */
    private static final Pattern USER_SCOPED_TOPIC =
            Pattern.compile("^/topic/(?:notifications|jobs)/([0-9a-fA-F-]{36})$");

    private final SessionValidator sessions;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor =
                MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }

        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            authenticate(accessor);
        } else if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            authoriseSubscription(accessor);
        }

        return message;
    }

    private void authenticate(StompHeaderAccessor accessor) {
        String token = bearerToken(accessor);

        // Same rule as HTTP: an access token, still honoured. Before, any validly
        // signed token was accepted here — a week-long refresh token included.
        UserPrincipal principal = sessions.resolve(token, SessionValidator.ACCESS)
                .map(UserPrincipal::new)
                // Refused outright rather than downgraded to anonymous: a connection that
                // silently loses its identity would fail later in confusing ways.
                .orElseThrow(() -> new IllegalArgumentException(
                        "A valid access token is required to connect."));

        accessor.setUser(new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities()));

        log.debug("WebSocket authenticated for {}", principal.getId());
    }

    private void authoriseSubscription(StompHeaderAccessor accessor) {
        String destination = accessor.getDestination();
        if (destination == null) {
            return;
        }

        Matcher matcher = USER_SCOPED_TOPIC.matcher(destination);
        if (!matcher.matches()) {
            return; // Group topics are guarded by membership checks on publish.
        }

        UUID requested = UUID.fromString(matcher.group(1));
        UUID actual = currentUserId(accessor);

        if (actual == null || !actual.equals(requested)) {
            log.warn("Refused subscription to {} by {}", destination, actual);
            throw new IllegalArgumentException("You cannot subscribe to another user's topic.");
        }
    }

    private UUID currentUserId(StompHeaderAccessor accessor) {
        if (accessor.getUser() instanceof UsernamePasswordAuthenticationToken auth
                && auth.getPrincipal() instanceof UserPrincipal principal) {
            return principal.getId();
        }
        return null;
    }

    private String bearerToken(StompHeaderAccessor accessor) {
        List<String> headers = accessor.getNativeHeader("Authorization");
        if (headers == null || headers.isEmpty()) {
            return null;
        }
        String value = headers.get(0);
        return value != null && value.startsWith("Bearer ") ? value.substring(7) : null;
    }
}
