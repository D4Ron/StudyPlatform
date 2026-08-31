package com.studyplatform.study.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;
import com.studyplatform.core.entity.User;

@Entity
@Table(name = "documents")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Document {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "uploaded_by", nullable = false)
    private User uploadedBy;

    // Nullable — solo users upload documents without a group
    /**
     * Group this document is scoped to, if any.
     *
     * <p>A bare id rather than a {@code @ManyToOne StudyGroup}: groups are their own
     * feature, and an association here would let this one navigate into their model.
     * Membership questions go through {@code StudyGroupLookup}. The database foreign
     * key is unchanged.
     */
    @Column(name = "group_id")
    private UUID groupId;

    @Column(nullable = false)
    private String filename;

    @Column(nullable = false)
    private String contentType;

    // Storage key — either S3 key or local path depending on storage backend
    @Column(nullable = false)
    private String storageKey;

    private long fileSize;

    // AI-generated summary (populated asynchronously after upload)
    @Column(columnDefinition = "TEXT")
    private String summary;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant uploadedAt;
}
