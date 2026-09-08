package com.studyplatform.groups.service;

import com.studyplatform.groups.dto.chat.ChatMessageResponse;
import com.studyplatform.groups.dto.chat.SendMessageRequest;
import com.studyplatform.groups.entity.ChatMessage;
import com.studyplatform.groups.entity.StudyGroup;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.exception.ApiException;
import com.studyplatform.groups.repository.ChatMessageRepository;
import com.studyplatform.groups.repository.StudyGroupRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ChatService {

    private final ChatMessageRepository chatRepository;
    private final StudyGroupRepository groupRepository;
    private final GroupService groupService;
    private final SimpMessagingTemplate messagingTemplate;

    /**
     * Saves a message and tells the group about it.
     *
     * <p>The broadcast lives here rather than on the transport, because both entry
     * points converge on this method. It used to live only on the WebSocket handler's
     * {@code @SendTo}, which meant a message sent over REST — which is what both the web
     * and mobile clients actually do — was stored and never pushed. Chat looked
     * real-time only if you happened to send from a socket, and everyone else had to
     * reload to see anything.
     *
     * <p>Because the broadcast is here, the WebSocket handler must not also carry
     * {@code @SendTo}: that would publish the same message twice for socket senders.
     */
    @Transactional
    public ChatMessageResponse send(User sender, SendMessageRequest request) {
        StudyGroup group = groupRepository.findById(request.getGroupId())
                .orElseThrow(() -> ApiException.notFound("Group not found"));
        groupService.requireMembership(sender.getId(), request.getGroupId());

        ChatMessage message = ChatMessage.builder()
                .group(group)
                .sender(sender)
                .content(request.getContent())
                .build();

        ChatMessageResponse saved = toResponse(chatRepository.save(message));
        messagingTemplate.convertAndSend("/topic/chat/" + request.getGroupId(), saved);
        return saved;
    }

    public List<ChatMessageResponse> getHistory(UUID groupId, UUID userId, int limit) {
        groupService.requireMembership(userId, groupId);
        return chatRepository.findByGroupIdOrderBySentAtDesc(groupId, PageRequest.of(0, limit))
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private ChatMessageResponse toResponse(ChatMessage msg) {
        return ChatMessageResponse.builder()
                .id(msg.getId())
                .groupId(msg.getGroup().getId())
                .senderId(msg.getSender().getId())
                .senderName(msg.getSender().getFullName())
                .content(msg.getContent())
                .sentAt(msg.getSentAt())
                .build();
    }
}
