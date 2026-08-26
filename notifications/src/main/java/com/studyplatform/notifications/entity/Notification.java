package com.studyplatform.notifications.entity;

import com.studyplatform.notifications.enums.NotificationType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;
import com.studyplatform.core.entity.User;

/**
 * An in-app notification for a single recipient.
 *
 * <p>Stored as well as pushed over WebSocket: the socket only reaches a client that
 * is currently connected, and the bell has to rebuild its list after a reload or for
 * a user who was offline when the event happened.
 */
@Entity
@Table(name = "notifications")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationType type;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String message;

    /**
     * Set when the notification originates in a group, so the UI can scope it.
     *
     * <p>A bare id rather than a {@code @ManyToOne StudyGroup}: groups belong to the
     * groups feature and notifications are shared infrastructure, so an association
     * here would point infrastructure at a feature. The database foreign key is
     * unchanged.
     */
    @Column(name = "group_id")
    private UUID groupId;

    /** In-app route the bell should open, e.g. {@code /groups/{id}/chat}. */
    private String linkPath;

    @Column(nullable = false)
    @Builder.Default
    private boolean read = false;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant createdAt;
}
