package com.studyplatform.study.repository;

import com.studyplatform.study.entity.StudySession;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public interface StudySessionRepository extends JpaRepository<StudySession, UUID> {

    List<StudySession> findByUserIdAndDeletedFalseOrderByStartTimeDesc(UUID userId);

    /**
     * Total time studied.
     *
     * <p>Excludes tombstoned sessions: a session the student deleted must stop counting
     * towards their totals, or the figure on the dashboard can only ever go up.
     */
    @Query("""
            SELECT COALESCE(SUM(TIMESTAMPDIFF(SECOND, s.startTime, s.endTime)), 0)
            FROM StudySession s
            WHERE s.user.id = :userId AND s.endTime IS NOT NULL AND s.deleted = false
            """)
    long getTotalStudySecondsForUser(UUID userId);

    long countByUserIdAndDeletedFalse(UUID userId);

    List<StudySession> findByUserIdAndDeletedFalseAndStartTimeAfterOrderByStartTimeDesc(
            UUID userId, Instant after);

    // ── Sync ─────────────────────────────────────────────────────────────
    //
    // These deliberately DO include tombstones: a pull has to carry deletions, or a
    // device can never tell "deleted elsewhere" from "not downloaded yet".

    List<StudySession> findByUserIdOrderByUpdatedAtAsc(UUID userId, Pageable pageable);

    List<StudySession> findByUserIdAndUpdatedAtAfterOrderByUpdatedAtAsc(
            UUID userId, Instant since, Pageable pageable);
}
