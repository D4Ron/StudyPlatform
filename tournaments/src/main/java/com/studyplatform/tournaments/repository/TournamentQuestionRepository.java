package com.studyplatform.tournaments.repository;

import com.studyplatform.tournaments.entity.TournamentQuestion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface TournamentQuestionRepository extends JpaRepository<TournamentQuestion, UUID> {

    @Query("SELECT q FROM TournamentQuestion q WHERE q.tournament.id = :tournamentId "
            + "ORDER BY q.position ASC, q.createdAt ASC")
    List<TournamentQuestion> findOrdered(@Param("tournamentId") UUID tournamentId);

    long countByTournamentId(UUID tournamentId);
}
