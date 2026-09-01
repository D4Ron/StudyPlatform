package com.studyplatform.tournaments.repository;

import com.studyplatform.tournaments.entity.TournamentParticipant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TournamentParticipantRepository
        extends JpaRepository<TournamentParticipant, UUID> {

    Optional<TournamentParticipant> findByTournamentIdAndUserId(UUID tournamentId, UUID userId);

    boolean existsByTournamentIdAndUserId(UUID tournamentId, UUID userId);

    /** Fetch-joins user and team: the leaderboard renders names outside a transaction. */
    @Query("SELECT p FROM TournamentParticipant p "
            + "JOIN FETCH p.user LEFT JOIN FETCH p.team "
            + "WHERE p.tournament.id = :tournamentId")
    List<TournamentParticipant> findForLeaderboard(@Param("tournamentId") UUID tournamentId);

    @Query("SELECT p.tournament.id FROM TournamentParticipant p WHERE p.user.id = :userId")
    List<UUID> findTournamentIdsForUser(@Param("userId") UUID userId);

    long countByTeamId(UUID teamId);
}
