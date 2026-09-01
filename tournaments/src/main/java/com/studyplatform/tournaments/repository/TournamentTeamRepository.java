package com.studyplatform.tournaments.repository;

import com.studyplatform.tournaments.entity.TournamentTeam;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface TournamentTeamRepository extends JpaRepository<TournamentTeam, UUID> {

    Optional<TournamentTeam> findByJoinCode(String joinCode);

    boolean existsByJoinCode(String joinCode);
}
