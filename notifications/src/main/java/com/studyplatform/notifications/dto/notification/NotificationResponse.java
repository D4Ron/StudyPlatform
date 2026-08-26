package com.studyplatform.notifications.dto.notification;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

/**
 * Mirrors {@code AppNotification} in {@code core/models/notification.models.ts}.
 * The same shape is delivered both by {@code GET /api/notifications/mine} and over
 * {@code /topic/notifications/{userId}} — the web upserts by id and cannot tell the
 * two apart, so they must not diverge.
 */
@Data
@Builder
public class NotificationResponse {
    private UUID id;
    private String type;
    private String title;
    private String message;
    private UUID groupId;
    private String linkPath;
    private boolean read;
    private Instant createdAt;
}
