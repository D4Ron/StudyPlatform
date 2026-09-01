package com.studyplatform.tournaments.entity;

import com.studyplatform.core.entity.User;
import com.studyplatform.tournaments.enums.TournamentStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

/**
 * A timed competition, run solo or in teams.
 *
 * <p>Replaces the old single-table Competition, whose questions lived in one jsonb blob.
 * Questions are rows now because they are authored, deleted and answered individually,
 * and because a submission has to point at one.
 */
@Entity
@Table(name = "tournaments")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Tournament {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    private String topic;

    /**
     * Scopes the tournament to a study group, if set.
     *
     * <p>A bare id: groups are their own feature, and membership questions go through
     * StudyGroupLookup.
     */
    @Column(name = "group_id")
    private UUID groupId;

    /**
     * Shareable join token, distinct from the id.
     *
     * <p>Anyone holding it can view and join, so it is a secret rather than an
     * identifier - hence a separate random value that can be rotated without changing
     * the tournament.
     */
    @Column(nullable = false, unique = true)
    private String inviteToken;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private TournamentStatus status = TournamentStatus.DRAFT;

    @Builder.Default
    private boolean teamsAllowed = false;

    /** Null until published; the window entrants may answer in. */
    private Instant startDate;
    private Instant endDate;

    @Version
    @Column(nullable = false)
    @Builder.Default
    private long version = 0L;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;

    /** Whether answers are being accepted right now. */
    public boolean isAcceptingSubmissions() {
        if (status != TournamentStatus.ONGOING) {
            return false;
        }
        Instant now = Instant.now();
        return (startDate == null || !now.isBefore(startDate))
                && (endDate == null || !now.isAfter(endDate));
    }
}
