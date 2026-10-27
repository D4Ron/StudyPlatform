package com.studyplatform.groups.repository;

import com.studyplatform.groups.entity.GroupMember;
import com.studyplatform.groups.enums.GroupRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import org.springframework.data.domain.Pageable;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface GroupMemberRepository extends JpaRepository<GroupMember, UUID> {

    List<GroupMember> findByUserId(UUID userId);

    List<GroupMember> findByGroupId(UUID groupId);

    Optional<GroupMember> findByUserIdAndGroupId(UUID userId, UUID groupId);

    boolean existsByUserIdAndGroupId(UUID userId, UUID groupId);

    long countByGroupId(UUID groupId);

    @Query("SELECT gm FROM GroupMember gm WHERE gm.group.id = :groupId AND gm.role = :role")
    List<GroupMember> findByGroupIdAndRole(UUID groupId, GroupRole role);

    /** Most recent arrivals first, for the activity feed. */
    List<GroupMember> findByGroupIdOrderByJoinedAtDesc(UUID groupId, Pageable pageable);
}
