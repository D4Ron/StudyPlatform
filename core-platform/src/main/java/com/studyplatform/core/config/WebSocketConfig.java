package com.studyplatform.core.config;

import com.studyplatform.core.websocket.WebSocketAuthInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final WebSocketAuthInterceptor authInterceptor;

    /**
     * The HTTP chain permits {@code /ws/**} so the handshake can complete, so identity
     * is established here on the STOMP CONNECT frame instead. Without this the socket
     * would be anonymous, and the per-user topics would be readable by anyone.
     */
    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(authInterceptor);
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        // Messages with /topic prefix are broadcast to subscribers
        config.enableSimpleBroker("/topic");
        // Messages with /app prefix are routed to @MessageMapping methods
        config.setApplicationDestinationPrefixes("/app");
    }

    /**
     * Two registrations for one path, and both are needed.
     *
     * <p>{@code withSockJS()} does not add a fallback alongside a native endpoint — it
     * replaces it. With only the SockJS registration, a plain WebSocket handshake to
     * {@code /ws} is answered with 400, because SockJS expects its own
     * {@code /ws/{server}/{session}/websocket} URLs and an {@code /ws/info} probe first.
     *
     * <p>The browser client uses SockJS and keeps its transport fallbacks. The mobile
     * client speaks STOMP over a plain WebSocket, where SockJS would be pure overhead:
     * there is no proxy to work around and no XHR-streaming fallback worth carrying into
     * a Kotlin Multiplatform target.
     *
     * <p>Same path for both is deliberate and safe: the raw handshake matches
     * {@code /ws} exactly, while SockJS serves {@code /ws/**} beneath it.
     */
    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // Native WebSocket — the mobile client.
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*");

        // SockJS, with its transport fallbacks — the browser client.
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*")
                .withSockJS();
    }
}
