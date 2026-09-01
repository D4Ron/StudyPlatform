package com.studyplatform.tournaments.entity;

import com.studyplatform.core.entity.User;
import com.studyplatform.tournaments.enums.ParticipantStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

/** One person's entry in a tournament, optionally as part of a team. */
@Entity
@Table(name = "tournament_participants",
        uniqueConstraints = @UniqueConstraint(columnNames = {"tournament_id", "user_id"}))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TournamentParticipant {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tournament_id", nullable = false)
    private Tournament tournament;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id")
    private TournamentTeam team;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private ParticipantStatus status = ParticipantStatus.REGISTERED;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant joinedAt;

    /** Withdrawn and disqualified entrants keep their submissions but leave the board. */
    public boolean isRanked() {
        return status == ParticipantStatus.REGISTERED || status == ParticipantStatus.ACTIVE;
    }
}
