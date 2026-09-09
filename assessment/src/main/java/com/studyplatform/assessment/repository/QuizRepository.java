package com.studyplatform.assessment.repository;

import com.studyplatform.assessment.entity.Quiz;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface QuizRepository extends JpaRepository<Quiz, UUID> {
    List<Quiz> findByUserIdOrderByCreatedAtDesc(UUID userId);
    List<Quiz> findByGuideIdOrderByCreatedAtDesc(UUID guideId);

    /**
     * The user's own quizzes matching {@code term}.
     *
     * <p>Title and topic only — deliberately not the {@code questions} JSON. Matching
     * inside it would surface a quiz because one of its answers contains the search
     * term, which is both a poor result and a way to probe answers without taking the
     * quiz.
     */
    @Query("SELECT q FROM Quiz q WHERE q.user.id = :userId "
            + "AND (LOWER(q.title) LIKE :term ESCAPE '!' "
            + "OR LOWER(q.topic) LIKE :term ESCAPE '!') "
            + "ORDER BY q.createdAt DESC")
    List<Quiz> search(@Param("userId") UUID userId,
                      @Param("term") String term,
                      Pageable pageable);
}
