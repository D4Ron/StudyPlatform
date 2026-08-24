package com.studyplatform.websocket;

import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.AccountType;
import com.studyplatform.core.repository.UserRepository;
import com.studyplatform.core.security.JwtTokenProvider;
import com.studyplatform.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import com.studyplatform.core.websocket.WebSocketAuthInterceptor;

/**
 * The WebSocket handshake is permitted by the HTTP security chain, so these rules are
 * the only thing standing between an anonymous client and another user's private
 * notification and job topics. Worth asserting directly.
 */
class WebSocketAuthInterceptorTest extends AbstractIntegrationTest {

    @Autowired private WebSocketAuthInterceptor interceptor;
    @Autowired private JwtTokenProvider tokenProvider;
    @Autowired private UserRepository userRepository;

    private User user;
    private User other;
    private String token;

    @BeforeEach
    void setUp() {
        user = save("ws-user");
        other = save("ws-other");
        token = tokenProvider.generateAccessToken(user.getId(), user.getEmail());
    }

    private User save(String prefix) {
        return userRepository.save(User.builder()
                .email(prefix + "-" + UUID.randomUUID() + "@example.com")
                .passwordHash("x").firstName("Test").lastName("User")
                .accountType(AccountType.STUDENT)
                .emailVerified(true)
                .build());
    }

    private Message<byte[]> frame(StompCommand command, String destination, String authHeader) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        if (destination != null) {
            accessor.setDestination(destination);
        }
        if (authHeader != null) {
            accessor.setNativeHeader("Authorization", authHeader);
        }
        accessor.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    private StompHeaderAccessor connectAs(String bearer) {
        Message<byte[]> message = frame(StompCommand.CONNECT, null, bearer);
        Message<?> result = interceptor.preSend(message, null);
        return StompHeaderAccessor.wrap(result);
    }

    // ── CONNECT ───────────────────────────────────────────────

    @Test
    void connectWithoutATokenIsRefused() {
        assertThatThrownBy(() -> interceptor.preSend(frame(StompCommand.CONNECT, null, null), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("access token");
    }

    @Test
    void connectWithAGarbageTokenIsRefused() {
        assertThatThrownBy(() ->
                interceptor.preSend(frame(StompCommand.CONNECT, null, "Bearer not-a-jwt"), null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void connectWithAValidTokenEstablishesThePrincipal() {
        Message<?> result = interceptor.preSend(frame(StompCommand.CONNECT, null, "Bearer " + token), null);

        assertThat(StompHeaderAccessor.wrap(result).getUser())
                .as("handlers rely on this instead of trusting a client-supplied sender id")
                .isNotNull();
    }

    // ── SUBSCRIBE ─────────────────────────────────────────────

    @Test
    void cannotSubscribeToAnotherUsersNotifications() {
        StompHeaderAccessor connected = connectAs("Bearer " + token);

        StompHeaderAccessor subscribe = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        subscribe.setDestination("/topic/notifications/" + other.getId());
        subscribe.setUser(connected.getUser());
        subscribe.setLeaveMutable(true);

        assertThatThrownBy(() -> interceptor.preSend(
                MessageBuilder.createMessage(new byte[0], subscribe.getMessageHeaders()), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("another user's topic");
    }

    @Test
    void cannotSubscribeToAnotherUsersJobs() {
        StompHeaderAccessor connected = connectAs("Bearer " + token);

        StompHeaderAccessor subscribe = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        subscribe.setDestination("/topic/jobs/" + other.getId());
        subscribe.setUser(connected.getUser());
        subscribe.setLeaveMutable(true);

        assertThatThrownBy(() -> interceptor.preSend(
                MessageBuilder.createMessage(new byte[0], subscribe.getMessageHeaders()), null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void canSubscribeToOwnTopics() {
        StompHeaderAccessor connected = connectAs("Bearer " + token);

        for (String destination : new String[]{
                "/topic/notifications/" + user.getId(),
                "/topic/jobs/" + user.getId()}) {

            StompHeaderAccessor subscribe = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
            subscribe.setDestination(destination);
            subscribe.setUser(connected.getUser());
            subscribe.setLeaveMutable(true);

            assertThat(interceptor.preSend(
                    MessageBuilder.createMessage(new byte[0], subscribe.getMessageHeaders()), null))
                    .as("a user must be able to receive their own %s", destination)
                    .isNotNull();
        }
    }

    @Test
    void groupTopicsAreNotBlockedByTheUserScopedRule() {
        StompHeaderAccessor connected = connectAs("Bearer " + token);

        StompHeaderAccessor subscribe = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        subscribe.setDestination("/topic/chat/" + UUID.randomUUID());
        subscribe.setUser(connected.getUser());
        subscribe.setLeaveMutable(true);

        assertThat(interceptor.preSend(
                MessageBuilder.createMessage(new byte[0], subscribe.getMessageHeaders()), null))
                .isNotNull();
    }
}
