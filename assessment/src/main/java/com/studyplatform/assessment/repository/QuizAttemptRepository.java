package com.studyplatform.assessment.repository;

import com.studyplatform.assessment.entity.QuizAttempt;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface QuizAttemptRepository extends JpaRepository<QuizAttempt, UUID> {
    List<QuizAttempt> findByUserIdOrderByCompletedAtDesc(UUID userId);
    List<QuizAttempt> findByQuizIdOrderByCompletedAtDesc(UUID quizId);

    @Query("SELECT AVG(a.score * 100.0 / a.totalPoints) FROM QuizAttempt a WHERE a.user.id = :userId AND a.totalPoints > 0")
    Double findAverageScoreByUserId(UUID userId);

    long countByUserId(UUID userId);

    // ── Sync ─────────────────────────────────────────────────────────────
    //
    // Ascending, because a pull walks forward through time from a cursor. There are no
    // tombstones to include: an attempt is never withdrawn.

    List<QuizAttempt> findByUserIdOrderByCompletedAtAsc(UUID userId, Pageable pageable);

    List<QuizAttempt> findByUserIdAndCompletedAtAfterOrderByCompletedAtAsc(
            UUID userId, java.time.Instant since, Pageable pageable);
}
