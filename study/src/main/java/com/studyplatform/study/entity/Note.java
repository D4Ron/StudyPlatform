package com.studyplatform.study.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;
import com.studyplatform.core.entity.User;

@Entity
@Table(name = "notes")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Note {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", nullable = false)
    private User author;

    /**
     * Group this note is scoped to, if any.
     *
     * <p>A bare id rather than a {@code @ManyToOne StudyGroup}: groups are their own
     * feature, and an association here would let this one navigate into their model.
     * Membership questions go through {@code StudyGroupLookup}. The database foreign
     * key is unchanged.
     */
    @Column(name = "group_id")
    private UUID groupId;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String content;

    private boolean sharedWithGroup;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;
}
