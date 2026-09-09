package com.studyplatform.groups.repository;

import com.studyplatform.groups.entity.StudyGroup;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface StudyGroupRepository extends JpaRepository<StudyGroup, UUID> {

    Optional<StudyGroup> findByInviteCode(String inviteCode);

    boolean existsByInviteCode(String inviteCode);

    /**
     * Groups the user belongs to, matching {@code term}.
     *
     * <p>The membership join is the authorisation, not a convenience: without it this
     * would list every group on the platform by name, and group names are not public.
     * Someone finds a group they are not in through an invite code, which is the whole
     * point of invite codes.
     */
    @Query("SELECT g FROM StudyGroup g "
            + "WHERE EXISTS (SELECT 1 FROM GroupMember m "
            + "              WHERE m.group.id = g.id AND m.user.id = :userId) "
            + "AND (LOWER(g.name) LIKE :term ESCAPE '!' "
            + "OR LOWER(g.description) LIKE :term ESCAPE '!') "
            + "ORDER BY g.name ASC")
    List<StudyGroup> search(@Param("userId") UUID userId,
                            @Param("term") String term,
                            Pageable pageable);
}
