package com.studyplatform.groups.repository;

import com.studyplatform.groups.entity.WorkSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import org.springframework.data.domain.Pageable;
import java.util.List;
import java.util.UUID;

@Repository
public interface WorkSessionRepository extends JpaRepository<WorkSession, UUID> {

    List<WorkSession> findByGroupIdOrderByScheduledAtDesc(UUID groupId);

    List<WorkSession> findByGroupIdAndScheduledAtAfterOrderByScheduledAtAsc(UUID groupId, Instant after);

    /** Newest scheduled first, for the activity feed. */
    List<WorkSession> findByGroupIdOrderByCreatedAtDesc(UUID groupId, Pageable pageable);
}
