package com.studyplatform.tournaments.entity;

import com.studyplatform.tournaments.enums.TournamentQuestionType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/**
 * One question in a tournament.
 *
 * <p>{@code payload} holds the type-specific body as jsonb, because the shapes differ
 * too much to share columns: an MCQ has options and a correct index, a code challenge
 * has starter code, a language and test cases. The web authoring screen produces these
 * shapes directly.
 *
 * <p>The correct answer lives in the payload and must never be sent to an entrant while
 * a tournament is running - {@code TournamentService} strips it.
 */
@Entity
@Table(name = "tournament_questions")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TournamentQuestion {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tournament_id", nullable = false)
    private Tournament tournament;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TournamentQuestionType type;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", nullable = false)
    private String payload;

    @Column(nullable = false)
    @Builder.Default
    private int points = 10;

    /** Display order. Ties are broken by creation time. */
    @Column(nullable = false)
    @Builder.Default
    private int position = 0;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant createdAt;

    /** Whether this type can be scored without a person looking at it. */
    public boolean isAutoScored() {
        return type == TournamentQuestionType.MCQ
                || type == TournamentQuestionType.TRUE_FALSE
                || type == TournamentQuestionType.CODE_CHALLENGE;
    }
}
