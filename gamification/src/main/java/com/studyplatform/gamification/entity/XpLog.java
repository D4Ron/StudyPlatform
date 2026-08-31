package com.studyplatform.gamification.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;
import com.studyplatform.core.entity.User;

@Entity
@Table(name = "xp_logs")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class XpLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /**
     * Subject the award related to, if any.
     *
     * <p>A bare id rather than a {@code @ManyToOne Topic}: topics belong to the study
     * feature, and an association here would point gamification straight at it. The
     * database foreign key is unchanged.
     */
    @Column(name = "topic_id")
    private UUID topicId;

    /**
     * The subject's name as it was when the award was made.
     *
     * <p>Deliberately denormalised. This is a ledger: an entry records what happened,
     * and joining a live topic to render history would both re-introduce the dependency
     * and silently rewrite the past when a subject is renamed or deleted.
     */
    @Column(name = "topic_name")
    private String topicName;

    @Column(nullable = false)
    private int xpEarned;

    @Column(nullable = false)
    private String source;

    private String sourceId;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant earnedAt;
}
