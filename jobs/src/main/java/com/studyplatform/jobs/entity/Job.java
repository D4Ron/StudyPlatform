package com.studyplatform.jobs.entity;

import com.studyplatform.jobs.enums.JobStatus;
import com.studyplatform.jobs.enums.JobType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;
import com.studyplatform.core.entity.User;

/**
 * A unit of long-running work — almost always an LLM call.
 *
 * <p>AI generation takes tens of seconds, which is too long to hold an HTTP request
 * open over the kind of connection this platform targets. Requests therefore return
 * a job immediately and the result is delivered over
 * {@code /topic/jobs/{userId}} when it is ready.
 *
 * <p>Jobs are persisted rather than held in memory so the task tray survives a page
 * reload, and so a user who closed the tab can still find what they started.
 */
@Entity
@Table(name = "jobs")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Job {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private JobType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private JobStatus status = JobStatus.PENDING;

    /** Human-readable label for the tray, e.g. "Guide : Algorithmes". */
    @Column(nullable = false)
    private String title;

    /** Id of whatever the job produced, so the client can navigate to it. */
    private UUID resultId;

    /** What {@link #resultId} points at: {@code guide}, {@code quiz}, … */
    private String resultType;

    /**
     * Optional inline result for work that produces no addressable entity — the web
     * reads it for recommendations, which have nowhere to navigate to.
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String resultPayload;

    /** User-facing failure reason. Never contains a stack trace or provider detail. */
    @Column(columnDefinition = "TEXT")
    private String errorMessage;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant createdAt;

    private Instant completedAt;
}
