package com.studyplatform.study.repository;

import com.studyplatform.study.entity.Document;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import org.springframework.data.domain.Pageable;
import java.util.List;
import java.util.UUID;

@Repository
public interface DocumentRepository extends JpaRepository<Document, UUID> {

    List<Document> findByUploadedByIdOrderByUploadedAtDesc(UUID userId);

    List<Document> findByGroupIdOrderByUploadedAtDesc(UUID groupId);

    List<Document> findByUploadedByIdAndGroupIdIsNullOrderByUploadedAtDesc(UUID userId);

    /** Most recently shared first, for the group activity feed. */
    List<Document> findByGroupIdOrderByUploadedAtDesc(UUID groupId, Pageable pageable);
}
