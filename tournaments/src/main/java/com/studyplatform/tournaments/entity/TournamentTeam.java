package com.studyplatform.tournaments.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

/**
 * A team competing together.
 *
 * <p>Team score is the sum of its members' submissions rather than a stored total, so
 * it cannot drift out of step with the submissions it is derived from.
 */
@Entity
@Table(name = "tournament_teams")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TournamentTeam {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tournament_id", nullable = false)
    private Tournament tournament;

    @Column(nullable = false)
    private String name;

    /** Short code teammates use to join. Unique across the platform, not per tournament. */
    @Column(nullable = false, unique = true)
    private String joinCode;

    @Column(name = "captain_id", nullable = false)
    private UUID captainId;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant createdAt;
}
