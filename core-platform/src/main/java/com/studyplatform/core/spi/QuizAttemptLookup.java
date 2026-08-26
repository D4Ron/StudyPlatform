package com.studyplatform.core.spi;

import java.util.UUID;

/**
 * What the rest of the platform is allowed to know about quiz attempts.
 *
 * <p>Assessment owns attempts, but badge thresholds, the dashboard, the teacher view,
 * and the recommendation engine all need to know how a learner is doing. Each was
 * using {@code QuizAttemptRepository} directly — including gamification, which is the
 * one module assessment already reports to through events.
 */
public interface QuizAttemptLookup {

    /** How many quizzes a learner has attempted. Drives badge thresholds and dashboards. */
    long countForUser(UUID userId);

    /**
     * Mean score across every attempt, as a percentage.
     *
     * @return null when the learner has not attempted a quiz — absent is not zero, and
     *         a dashboard should say "no data" rather than "0%"
     */
    Double averageScoreForUser(UUID userId);
}
