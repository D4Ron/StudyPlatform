package com.studyplatform.study.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;
import com.studyplatform.core.entity.User;

@Entity
@Table(name = "notes")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Note {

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
    @JoinColumn(name = "author_id", nullable = false)
    private User author;

    /**
     * Group this note is scoped to, if any.
     *
     * <p>A bare id rather than a {@code @ManyToOne StudyGroup}: groups are their own
     * feature, and an association here would let this one navigate into their model.
     * Membership questions go through {@code StudyGroupLookup}. The database foreign
     * key is unchanged.
     */
    @Column(name = "group_id")
    private UUID groupId;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String content;

    private boolean sharedWithGroup;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;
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
