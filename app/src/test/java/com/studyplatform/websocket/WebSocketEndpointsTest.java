package com.studyplatform.websocket;

import com.studyplatform.support.AbstractIntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * That both WebSocket transports are actually reachable.
 *
 * <p>This exists because of a failure that is invisible from the server side.
 * {@code withSockJS()} does not add a fallback next to a native endpoint — it replaces
 * it. With only the SockJS registration the browser worked perfectly and a plain
 * WebSocket handshake to {@code /ws} was answered with 400, so nothing looked wrong
 * until a mobile client tried to connect. Nothing in the configuration reads as broken,
 * which is exactly why this needs a test rather than a careful reading.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WebSocketEndpointsTest extends AbstractIntegrationTest {

    /**
     * The frame terminator STOMP requires.
     *
     * <p>Built as {@code (char) 0} rather than written into a string literal: a raw NUL
     * byte in a source file does not survive every editor, and an escape is easy to
     * mistype as a space — which produces a frame the broker ignores and a test that
     * passes for the wrong reason.
     */
    private static final char NUL = (char) 0;

    /** A CONNECT frame with no Authorization header — what an anonymous client sends. */
    private static final String CONNECT_WITHOUT_TOKEN =
            "CONNECT\naccept-version:1.2\nheart-beat:0,0\n\n" + NUL;

    @LocalServerPort
    int port;

    @Test
    @DisplayName("a native WebSocket handshake to /ws is accepted — the mobile client's path")
    void nativeHandshakeSucceeds() throws Exception {
        CountDownLatch opened = new CountDownLatch(1);
        AtomicReference<WebSocketSession> session = new AtomicReference<>();

        WebSocketHandler handler = new AbstractWebSocketHandler() {
            @Override
            public void afterConnectionEstablished(WebSocketSession ws) {
                session.set(ws);
                opened.countDown();
            }
        };

        new StandardWebSocketClient()
                .execute(handler, "ws://localhost:" + port + "/ws")
                .get(10, TimeUnit.SECONDS);

        assertThat(opened.await(10, TimeUnit.SECONDS))
                .as("native /ws handshake completed")
                .isTrue();
        assertThat(session.get().isOpen()).isTrue();

        session.get().close(CloseStatus.NORMAL);
    }

    @Test
    @DisplayName("an unauthenticated STOMP CONNECT is refused")
    void connectWithoutTokenIsRefused() throws Exception {
        CountDownLatch replied = new CountDownLatch(1);
        AtomicReference<String> reply = new AtomicReference<>();

        WebSocketHandler handler = new AbstractWebSocketHandler() {
            @Override
            public void afterConnectionEstablished(WebSocketSession ws) throws Exception {
                ws.sendMessage(new TextMessage(CONNECT_WITHOUT_TOKEN));
            }

            @Override
            protected void handleTextMessage(WebSocketSession ws, TextMessage message) {
                reply.set(message.getPayload());
                replied.countDown();
            }

            @Override
            public void afterConnectionClosed(WebSocketSession ws, CloseStatus status) {
                // Closing without a reply is also a refusal, and an acceptable one.
                replied.countDown();
            }
        };

        WebSocketSession ws = new StandardWebSocketClient()
                .execute(handler, "ws://localhost:" + port + "/ws")
                .get(10, TimeUnit.SECONDS);

        assertThat(replied.await(10, TimeUnit.SECONDS)).isTrue();
        assertThat(reply.get())
                .as("an anonymous CONNECT must never be answered with CONNECTED")
                .doesNotStartWith("CONNECTED");

        if (ws.isOpen()) {
            ws.close(CloseStatus.NORMAL);
        }
    }
}
