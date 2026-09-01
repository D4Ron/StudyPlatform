package com.studyplatform.content.entity;

import com.studyplatform.content.enums.CourseStatus;
import com.studyplatform.core.enums.EducationLevel;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;
import com.studyplatform.core.entity.User;

/**
 * A teacher-authored course.
 *
 * <p>{@code content} holds the chapter/block document the web editor produces, stored
 * as {@code jsonb}. Its shape is defined by {@code CourseContent} in
 * {@code core/models/course.models.ts} on the web client — chapters, each with an
 * ordered list of typed blocks (heading, paragraph, image, video, code, quote, list,
 * link). The backend deliberately does not model blocks as rows: the editor treats the
 * document as a unit, and nothing queries inside it.
 *
 * <p>As a table introduced after the offline-sync design was settled, this carries the
 * sync columns from the start: an optimistic-locking {@code version} and a soft-delete
 * flag so deletions propagate to clients rather than silently vanishing.
 */
@Entity
@Table(name = "courses")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Course {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", nullable = false)
    private User author;

    @Column(nullable = false)
    private String title;

    /** URL-safe identifier used by the public reader route (`/cours/:slug`). */
    @Column(nullable = false, unique = true)
    private String slug;

    @Column(columnDefinition = "TEXT")
    private String summary;

    /** Free text, aligned with the domain labels used in onboarding. */
    private String domain;

    @Enumerated(EnumType.STRING)
    private EducationLevel level;

    private String coverImageUrl;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", nullable = false)
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private CourseStatus status = CourseStatus.DRAFT;

    @Column(nullable = false)
    @Builder.Default
    private int viewCount = 0;

    private Instant publishedAt;

    // ── Seed library ──────────────────────────────────────────

    /**
     * Marks a course installed by the seeder rather than authored by a user.
     *
     * <p>Kept distinct from "published" so the seeder can recognise its own rows and
     * refresh them without ever touching something a teacher wrote.
     */
    @Column(nullable = false)
    @Builder.Default
    private boolean seed = false;

    /**
     * Where the material came from, for openly licensed content.
     *
     * <p>Not optional in practice: CC BY requires attribution, so a seeded course
     * without these three fields is a licence breach rather than a cosmetic gap. They
     * are stored on the record so the reader can display them, rather than living in a
     * seeding script nobody reads.
     */
    private String sourceName;
    private String sourceUrl;
    private String licence;

    // ── Sync support ──────────────────────────────────────────

    @Version
    @Column(nullable = false)
    @Builder.Default
    private long version = 0L;

    @Column(nullable = false)
    @Builder.Default
    private boolean deleted = false;

    private Instant deletedAt;

    // ── Timestamps ────────────────────────────────────────────

    @CreationTimestamp
    @Column(updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;
}
