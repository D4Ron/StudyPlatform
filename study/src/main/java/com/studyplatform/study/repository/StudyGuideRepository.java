package com.studyplatform.study.repository;

import com.studyplatform.study.entity.StudyGuide;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface StudyGuideRepository extends JpaRepository<StudyGuide, UUID> {

    List<StudyGuide> findByUserIdOrderByCreatedAtDesc(UUID userId);

    List<StudyGuide> findByTopicIdOrderByCreatedAtDesc(UUID topicId);

    /** Cheaper than loading every guide just to count them. */
    long countByUserId(UUID userId);
}
