package com.studyplatform.tournaments.repository;

import com.studyplatform.tournaments.entity.Tournament;
import com.studyplatform.tournaments.enums.TournamentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TournamentRepository extends JpaRepository<Tournament, UUID> {

    Optional<Tournament> findByInviteToken(String inviteToken);

    boolean existsByInviteToken(String inviteToken);

    /** Open tournaments anyone may see: published, not scoped to a group. */
    @Query("SELECT t FROM Tournament t WHERE t.groupId IS NULL "
            + "AND t.status IN :statuses ORDER BY t.startDate ASC NULLS LAST")
    List<Tournament> findPublic(@Param("statuses") List<TournamentStatus> statuses);

    @Query("SELECT t FROM Tournament t WHERE t.groupId IN :groupIds "
            + "AND t.status IN :statuses ORDER BY t.startDate ASC NULLS LAST")
    List<Tournament> findForGroups(@Param("groupIds") List<UUID> groupIds,
                                   @Param("statuses") List<TournamentStatus> statuses);

    @Query("SELECT t FROM Tournament t WHERE t.createdBy.id = :userId ORDER BY t.createdAt DESC")
    List<Tournament> findAuthoredBy(@Param("userId") UUID userId);
}
