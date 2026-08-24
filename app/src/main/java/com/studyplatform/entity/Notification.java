package com.studyplatform.entity;

import com.studyplatform.enums.NotificationType;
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

    /** Set when the notification originates in a group, so the UI can scope it. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id")
    private StudyGroup group;

    /** In-app route the bell should open, e.g. {@code /groups/{id}/chat}. */
    private String linkPath;

    @Column(nullable = false)
    @Builder.Default
    private boolean read = false;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant createdAt;
}
