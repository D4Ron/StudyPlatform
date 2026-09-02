package com.studyplatform.assessment.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;
import com.studyplatform.core.entity.User;

@Entity
@Table(name = "quiz_attempts")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class QuizAttempt {

    /**
     * Assigned by the client at creation time rather than by the database.
     *
     * <p>An attempt taken offline needs its final identity before it is uploaded, or a
     * retried upload could not be recognised as the same attempt and the student would
     * be credited twice. {@code @PrePersist} fills it in for attempts submitted online,
     * so both paths work.
     */
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "quiz_id", nullable = false)
    private Quiz quiz;

    private int score;
    private int totalPoints;
    private int correctCount;
    private int totalQuestions;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String answers;

    private int timeTakenSeconds;

    /**
     * Both the creation time and the pull cursor.
     *
     * <p>An attempt is never edited, so it needs no separate {@code updatedAt}: the
     * moment it was recorded is the only moment it ever changed.
     */
    @CreationTimestamp
    @Column(updatable = false, nullable = false)
    private Instant completedAt;

    @PrePersist
    void assignIdIfAbsent() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }
}
