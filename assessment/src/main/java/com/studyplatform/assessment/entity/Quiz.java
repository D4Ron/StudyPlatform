package com.studyplatform.assessment.entity;

import com.studyplatform.core.enums.Difficulty;
import com.studyplatform.core.enums.QuizType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;
import com.studyplatform.core.entity.User;

@Entity
@Table(name = "quizzes")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Quiz {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /**
     * The guide this quiz was generated from, if any.
     *
     * <p>Held as a bare id rather than a {@code @ManyToOne StudyGuide}: guides belong
     * to the study feature and quizzes to assessment, so an object association here
     * would let assessment navigate into study's model and make the two inseparable.
     * Assessment asks {@code StudyGuideLookup} when it needs more than the id.
     *
     * <p>The database foreign key is unchanged — referential integrity is still
     * enforced while both live in one schema.
     */
    @Column(name = "guide_id")
    private UUID guideId;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String topic;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Difficulty difficulty;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private QuizType quizType;

    private int questionCount;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", nullable = false)
    private String questions;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant createdAt;
}
