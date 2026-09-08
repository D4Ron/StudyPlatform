package com.studyplatform.groups.websocket;

import com.studyplatform.groups.dto.chat.ChatMessageResponse;
import com.studyplatform.groups.dto.chat.SendMessageRequest;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.security.UserPrincipal;
import com.studyplatform.groups.service.ChatService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.time.Instant;
import java.util.UUID;

/**
 * WebSocket message handler for real-time features.
 *
 * Channels:
 * - /topic/chat/{groupId}     — group chat messages
 * - /topic/notes/{groupId}    — note edit broadcasts
 * - /topic/pomodoro/{groupId} — shared Pomodoro timer state
 */
@Controller
@RequiredArgsConstructor
@Slf4j
public class WebSocketMessageHandler {

    private final SimpMessagingTemplate messagingTemplate;
    private final ChatService chatService;

    // ── Chat ──────────────────────────────────────────────────

    /**
     * Persists a chat message and broadcasts the stored row.
     *
     * <p>The sender is taken from the authenticated STOMP session, never from the
     * payload: a client-supplied sender id would let anyone post as anyone. The
     * message is saved through {@link ChatService}, which also enforces group
     * membership — previously this handler echoed a synthetic message with a random
     * id and never wrote anything, so messages sent over the socket vanished on
     * reload.
     */
    @MessageMapping("/chat/{groupId}")
    public void handleChatMessage(
            @DestinationVariable String groupId,
            WsChatMessage message,
            Principal principal) {

        User sender = requireUser(principal);

        SendMessageRequest request = new SendMessageRequest();
        request.setGroupId(UUID.fromString(groupId));
        request.setContent(message.getContent());

        // Returns void, and no @SendTo. ChatService broadcasts, because a message sent
        // over REST has to reach the group too — and it is the same broadcast either
        // way, so doing it here as well would deliver socket messages twice.
        chatService.send(sender, request);
        log.debug("WS chat persisted in group {} from {}", groupId, sender.getEmail());
    }

    private User requireUser(Principal principal) {
        if (principal instanceof UsernamePasswordAuthenticationToken auth
                && auth.getPrincipal() instanceof UserPrincipal userPrincipal) {
            return userPrincipal.getUser();
        }
        throw new IllegalArgumentException("Not authenticated.");
    }

    // ── Notes ─────────────────────────────────────────────────

    @MessageMapping("/notes/{groupId}")
    @SendTo("/topic/notes/{groupId}")
    public WsNoteUpdate handleNoteUpdate(
            @DestinationVariable String groupId,
            WsNoteUpdate update) {

        log.debug("WS note update in group {}: note {} by {}",
                groupId, update.getNoteId(), update.getEditorName());
        return update;
    }

    // ── Pomodoro ──────────────────────────────────────────────

    @MessageMapping("/pomodoro/{groupId}")
    @SendTo("/topic/pomodoro/{groupId}")
    public WsPomodoroState handlePomodoroAction(
            @DestinationVariable String groupId,
            WsPomodoroState state) {

        log.info("WS pomodoro in group {}: action={}, minutes={}",
                groupId, state.getAction(), state.getMinutes());
        state.setTimestamp(Instant.now().toString());
        return state;
    }

    // ── WebSocket message types ───────────────────────────────

    @Data
    public static class WsChatMessage {
        private String senderId;
        private String senderName;
        private String content;
    }

    @Data
    public static class WsNoteUpdate {
        private String noteId;
        private String editorId;
        private String editorName;
        private String content;
        private String action; // EDIT, CURSOR_MOVE
    }

    @Data
    public static class WsPomodoroState {
        private String action; // START, PAUSE, RESET, COMPLETE
        private int minutes;
        private String startedBy;
        private String timestamp;
    }
}
