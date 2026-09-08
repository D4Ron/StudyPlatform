package com.studyplatform.service;

import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.AccountType;
import com.studyplatform.core.repository.UserRepository;
import com.studyplatform.groups.dto.chat.ChatMessageResponse;
import com.studyplatform.groups.dto.chat.SendMessageRequest;
import com.studyplatform.groups.dto.group.CreateGroupRequest;
import com.studyplatform.groups.dto.group.GroupResponse;
import com.studyplatform.groups.service.ChatService;
import com.studyplatform.groups.service.GroupService;
import com.studyplatform.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

/**
 * That sending a chat message actually tells the group.
 *
 * <p>This is here because the broadcast was missing for a long time and nothing looked
 * wrong. The WebSocket handler carried {@code @SendTo}, so a message sent over a socket
 * was published — but both clients send over REST, and that path only wrote a row.
 * Chat appeared to work: messages persisted, and a reload showed them. It simply was
 * never live for anybody, which is not something a passing test suite or a reading of
 * {@code ChatService} would have revealed.
 */
class ChatBroadcastTest extends AbstractIntegrationTest {

    @Autowired ChatService chatService;
    @Autowired GroupService groupService;
    @Autowired UserRepository userRepository;

    @MockBean SimpMessagingTemplate messagingTemplate;

    private User member;
    private GroupResponse group;

    @BeforeEach
    void setUp() {
        member = userRepository.save(User.builder()
                .email("chat-" + UUID.randomUUID() + "@example.com")
                .passwordHash("x").firstName("Ama").lastName("Kodjo")
                .accountType(AccountType.STUDENT).emailVerified(true).build());

        CreateGroupRequest request = new CreateGroupRequest();
        request.setName("Groupe de revision");
        request.setDescription("Pour les tests");
        group = groupService.create(member, request);
    }

    @Test
    @DisplayName("a message sent through the service is broadcast to the group's topic")
    void sendBroadcasts() {
        SendMessageRequest request = new SendMessageRequest();
        request.setGroupId(group.getId());
        request.setContent("Bonjour tout le monde");

        ChatMessageResponse saved = chatService.send(member, request);

        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(messagingTemplate)
                .convertAndSend(eq("/topic/chat/" + group.getId()), payload.capture());

        assertThat(payload.getValue())
                .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories
                        .type(ChatMessageResponse.class))
                .satisfies(broadcast -> {
                    // The stored row, not a synthetic echo: a client that upserts by id
                    // has to see the same id it would get from the history endpoint.
                    assertThat(broadcast.getId()).isEqualTo(saved.getId());
                    assertThat(broadcast.getContent()).isEqualTo("Bonjour tout le monde");
                    assertThat(broadcast.getSenderName()).isEqualTo("Ama Kodjo");
                });
    }

    @Test
    @DisplayName("a rejected send broadcasts nothing")
    void rejectedSendDoesNotBroadcast() {
        User stranger = userRepository.save(User.builder()
                .email("stranger-" + UUID.randomUUID() + "@example.com")
                .passwordHash("x").firstName("Kofi").lastName("Mensah")
                .accountType(AccountType.STUDENT).emailVerified(true).build());

        SendMessageRequest request = new SendMessageRequest();
        request.setGroupId(group.getId());
        request.setContent("Je ne suis pas membre");

        // Membership is checked before anything is written, so a non-member must not be
        // able to put a message in front of a group they cannot see.
        try {
            chatService.send(stranger, request);
        } catch (RuntimeException expected) {
            // The refusal itself is covered elsewhere; what matters here is the silence.
        }

        verify(messagingTemplate, org.mockito.Mockito.never())
                .convertAndSend(any(String.class), any(Object.class));
    }
}
