package com.studyplatform.core.event;

import java.util.UUID;

/**
 * Something a learner did that other parts of the platform may want to react to.
 *
 * <p>These carry <em>facts</em>, never rewards. A feature reports that a quiz was
 * completed; it does not decide that this is worth thirty points. Before this existed,
 * study and assessment code read {@code XpService.XP_QUIZ_COMPLETED} directly, which
 * put the scoring policy in the caller and made gamification impossible to separate —
 * and meant changing a reward required editing the features that trigger it.
 *
 * <p>Gamification is the obvious consumer today, but nothing here assumes that.
 * Recommendations, streaks, or teacher analytics can subscribe without any publisher
 * knowing they exist.
 *
 * <p>Consume these with {@code @TransactionalEventListener(AFTER_COMMIT)} and
 * {@code @Transactional(REQUIRES_NEW)}: a reward is a consequence of the activity, and
 * failing to award it must never roll back the activity itself.
 */
public sealed interface LearningActivityEvent {

    /** The learner the activity belongs to. */
    UUID userId();

    /** Subject the activity relates to, when one is known. May be null. */
    default UUID topicId() {
        return null;
    }

    /**
     * The subject's name at the moment of the activity. May be null.
     *
     * <p>Carried on the event rather than looked up by the consumer. The publisher
     * already has it, and a consumer that resolved an id would have to reach into the
     * feature that owns topics — which is precisely the dependency these events exist
     * to remove.
     */
    default String topicName() {
        return null;
    }

    record StudyGuideGenerated(UUID userId, UUID guideId, UUID topicId, String topicName)
            implements LearningActivityEvent {}

    record ConceptExplained(UUID userId, UUID explanationId)
            implements LearningActivityEvent {}

    /**
     * @param perfectScore every question answered correctly — gamification decides
     *                     whether that earns anything extra
     */
    record QuizAttemptCompleted(
            UUID userId, UUID quizId, UUID topicId, String topicName, boolean perfectScore)
            implements LearningActivityEvent {}

    record CompetitionCompleted(UUID userId, UUID competitionId, boolean perfectScore)
            implements LearningActivityEvent {}
}
