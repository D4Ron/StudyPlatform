package com.studyplatform.tournaments.entity;

import com.studyplatform.tournaments.enums.SubmissionStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

/**
 * An answer to one question by one participant.
 *
 * <p>Append-only and server-authoritative. A submission records what someone actually
 * sent at a point in time, so it is never edited and never overwritten by a later
 * offline sync - a stale device must not be able to rewrite a competition result. The
 * unique constraint enforces one answer per question per participant; a second attempt
 * is rejected rather than replacing the first.
 */
@Entity
@Table(name = "tournament_submissions",
        uniqueConstraints = @UniqueConstraint(columnNames = {"participant_id", "question_id"}))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TournamentSubmission {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "participant_id", nullable = false)
    private TournamentParticipant participant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id", nullable = false)
    private TournamentQuestion question;

    /** Exactly what was submitted: a chosen option, prose, or source code. */
    @Column(columnDefinition = "TEXT")
    private String answer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private SubmissionStatus status = SubmissionStatus.PENDING;

    @Column(nullable = false)
    @Builder.Default
    private int score = 0;

    /** Runner output or grader notes, shown back to the entrant afterwards. */
    @Column(columnDefinition = "TEXT")
    private String feedback;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant submittedAt;

    private Instant scoredAt;
}
