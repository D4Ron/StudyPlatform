package com.studyplatform.study.repository;

import com.studyplatform.study.entity.Topic;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TopicRepository extends JpaRepository<Topic, UUID> {

    /**
     * The user's topics.
     *
     * <p>Excludes tombstones. A soft-deleted topic still exists as a row so the deletion
     * can propagate to the student's other devices, but it must never come back from the
     * API as though it were live.
     */
    List<Topic> findByUserIdAndDeletedFalseOrderByCreatedAtDesc(UUID userId);

    Optional<Topic> findByUserIdAndNameIgnoreCase(UUID userId, String name);

    boolean existsByUserIdAndNameIgnoreCaseAndDeletedFalse(UUID userId, String name);

    // ── Sync ─────────────────────────────────────────────────────────────
    //
    // These deliberately DO include tombstones: a pull has to carry deletions, or a
    // device can never tell "deleted elsewhere" from "not downloaded yet".

    List<Topic> findByUserIdOrderByUpdatedAtAsc(UUID userId, Pageable pageable);

    List<Topic> findByUserIdAndUpdatedAtAfterOrderByUpdatedAtAsc(
            UUID userId, Instant since, Pageable pageable);
}
