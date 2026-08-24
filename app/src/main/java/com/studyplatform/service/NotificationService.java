package com.studyplatform.service;

import com.studyplatform.dto.notification.NotificationResponse;
import com.studyplatform.entity.Notification;
import com.studyplatform.entity.StudyGroup;
import com.studyplatform.core.entity.User;
import com.studyplatform.enums.NotificationType;
import com.studyplatform.core.exception.ApiException;
import com.studyplatform.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Creates and delivers in-app notifications.
 *
 * <p>Every notification is persisted and then pushed to {@code /topic/notifications/{userId}}.
 * Persisting matters as much as pushing: the socket only reaches clients that happen
 * to be connected, and the bell must still be right for someone who was offline.
 *
 * <p>When the {@code notifications} module is extracted, {@link #notify} becomes its
 * public API and callers reach it through a domain event rather than a direct call.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    /** The bell shows a recent window, not the user's entire history. */
    private static final int RECENT_LIMIT = 50;

    private final NotificationRepository notificationRepository;
    private final SimpMessagingTemplate messagingTemplate;

    public List<NotificationResponse> listMine(UUID userId) {
        return notificationRepository.findRecent(userId, PageRequest.of(0, RECENT_LIMIT))
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public void markRead(UUID notificationId, UUID userId) {
        Notification notification = notificationRepository.findOwned(notificationId, userId)
                .orElseThrow(() -> ApiException.notFound("Notification not found"));

        if (!notification.isRead()) {
            notification.setRead(true);
            notificationRepository.save(notification);
        }
    }

    @Transactional
    public void markAllRead(UUID userId) {
        notificationRepository.markAllRead(userId);
    }

    // ── Creation ──────────────────────────────────────────────

    @Transactional
    public void notify(User recipient, NotificationType type, String title,
                       String message, StudyGroup group, String linkPath) {

        Notification notification = notificationRepository.save(Notification.builder()
                .user(recipient)
                .type(type)
                .title(title)
                .message(message)
                .group(group)
                .linkPath(linkPath)
                .build());

        push(recipient.getId(), toResponse(notification));
    }

    /**
     * Notifies several users at once — the common case, since most notifications
     * announce something that happened in a group.
     */
    @Transactional
    public void notifyAll(Collection<User> recipients, NotificationType type, String title,
                          String message, StudyGroup group, String linkPath) {
        recipients.forEach(r -> notify(r, type, title, message, group, linkPath));
    }

    private void push(UUID userId, NotificationResponse payload) {
        try {
            messagingTemplate.convertAndSend("/topic/notifications/" + userId, payload);
        } catch (Exception e) {
            // The row is already committed, so the bell will still be correct on the
            // next load. A broker hiccup must not roll back the caller's work.
            log.warn("Could not push notification to {}: {}", userId, e.getMessage());
        }
    }

    private NotificationResponse toResponse(Notification n) {
        return NotificationResponse.builder()
                .id(n.getId())
                .type(n.getType().name())
                .title(n.getTitle())
                .message(n.getMessage())
                .groupId(n.getGroup() != null ? n.getGroup().getId() : null)
                .linkPath(n.getLinkPath())
                .read(n.isRead())
                .createdAt(n.getCreatedAt())
                .build();
    }
}
