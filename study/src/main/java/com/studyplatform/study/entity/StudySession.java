package com.studyplatform.study.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;
import com.studyplatform.core.entity.User;

@Entity
@Table(name = "study_sessions")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class StudySession {

    /**
     * Assigned by the client at creation time rather than by the database.
     *
     * <p>A record created offline needs its final identity immediately: anything it
     * references locally would otherwise have to be re-keyed after upload, and a
     * retried upload could not be recognised as the same record. {@code @PrePersist}
     * fills it in for records created on the server, so both paths work.
     */
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "topic_id")
    private Topic topic;

    @Column(nullable = false)
    private Instant startTime;

    private Instant endTime;

    private int focusScore;

    private String activity;

    @UpdateTimestamp
    private Instant updatedAt;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant createdAt;
    // ── Sync support ──────────────────────────────────────────

    /** Optimistic lock, and the value a client compares against to detect a conflict. */
    @Version
    @Column(nullable = false)
    @Builder.Default
    private long version = 0L;

    /**
     * Soft delete. A deletion has to travel as a record rather than an absence, or a
     * device can never tell "deleted elsewhere" from "not downloaded yet".
     */
    @Column(nullable = false)
    @Builder.Default
    private boolean deleted = false;

    private Instant deletedAt;

    @PrePersist
    void assignIdIfAbsent() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

}
