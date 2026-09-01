package com.studyplatform.tournaments.repository;

import com.studyplatform.tournaments.entity.TournamentSubmission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface TournamentSubmissionRepository
        extends JpaRepository<TournamentSubmission, UUID> {

    boolean existsByParticipantIdAndQuestionId(UUID participantId, UUID questionId);

    @Query("SELECT COALESCE(SUM(s.score), 0) FROM TournamentSubmission s "
            + "WHERE s.participant.id = :participantId")
    int totalScoreFor(@Param("participantId") UUID participantId);

    /**
     * Scores for every participant in one query - the leaderboard would otherwise be
     * one query per entrant, which is the classic N+1 on the hottest read in the
     * feature.
     */
    @Query("SELECT s.participant.id, COALESCE(SUM(s.score), 0), COUNT(s) "
            + "FROM TournamentSubmission s WHERE s.participant.tournament.id = :tournamentId "
            + "GROUP BY s.participant.id")
    List<Object[]> scoresByParticipant(@Param("tournamentId") UUID tournamentId);

    @Query("SELECT s FROM TournamentSubmission s WHERE s.participant.id = :participantId")
    List<TournamentSubmission> findForParticipant(@Param("participantId") UUID participantId);
}
