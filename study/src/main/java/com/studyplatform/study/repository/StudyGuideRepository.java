package com.studyplatform.study.repository;

import com.studyplatform.study.entity.StudyGuide;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface StudyGuideRepository extends JpaRepository<StudyGuide, UUID> {

    List<StudyGuide> findByUserIdOrderByCreatedAtDesc(UUID userId);

    List<StudyGuide> findByTopicIdOrderByCreatedAtDesc(UUID topicId);

    /** Cheaper than loading every guide just to count them. */
    long countByUserId(UUID userId);

    /**
     * Guides belonging to {@code userId} whose title or concept contains {@code term}.
     *
     * <p>Scoped to the owner in the query rather than filtered afterwards: search must
     * not be a way to read someone else's guides, and a filter applied later is one
     * refactor away from being dropped.
     *
     * <p><b>Not the body.</b> {@code content} is a {@code jsonb} column holding the
     * generated document, and Hibernate rightly refuses {@code lower()} on it. Casting to
     * text would work but would match the JSON structure as readily as the prose —
     * returning a guide because the word appears in a key — and any snippet drawn from
     * it would be braces. Searching guide bodies properly means extracting their text,
     * which is a different job from this one.
     *
     * <p>{@code LOWER(...) LIKE} rather than full-text search: the honest choice at this
     * size. A GIN index and {@code tsquery} would be faster on a large table and carry a
     * language configuration, a migration, and a stemming dialect for content that is
     * mostly French. Worth doing when the row counts justify it, not before.
     */
    @Query("SELECT g FROM StudyGuide g WHERE g.user.id = :userId "
            + "AND (LOWER(g.title) LIKE :term ESCAPE '!' "
            + "OR LOWER(g.specificConcept) LIKE :term ESCAPE '!') "
            + "ORDER BY g.createdAt DESC")
    List<StudyGuide> search(@Param("userId") UUID userId,
                            @Param("term") String term,
                            Pageable pageable);
}
