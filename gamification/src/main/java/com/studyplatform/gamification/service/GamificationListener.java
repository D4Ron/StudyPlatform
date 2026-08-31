package com.studyplatform.gamification.service;

import com.studyplatform.core.entity.User;
import com.studyplatform.core.event.LearningActivityEvent;
import com.studyplatform.core.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.UUID;

/**
 * Turns learning activity into XP and badges.
 *
 * <p>This is where the reward policy lives. Features report what happened and stay
 * ignorant of what it is worth, so changing the value of a perfect quiz is a change
 * here alone — previously it meant editing whichever feature triggered the award.
 *
 * <p>Every handler runs after the triggering transaction commits, in a transaction of
 * its own. A reward is a consequence, never a precondition: a failure while awarding XP
 * must not roll back the quiz attempt that earned it. That is not hypothetical — a
 * listener sharing the publisher's transaction is exactly how a bad group invite code
 * once silently rolled back an email verification.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class GamificationListener {

    private final XpService xpService;
    private final BadgeService badgeService;
    private final UserRepository userRepository;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onStudyGuideGenerated(LearningActivityEvent.StudyGuideGenerated event) {
        withUser(event.userId(), user -> {
            xpService.awardXp(user, event.topicId(), event.topicName(),
                    XpService.XP_GUIDE_COMPLETED,
                    "GUIDE_COMPLETED", event.guideId().toString());
            badgeService.checkAndAwardBadges(user);
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onConceptExplained(LearningActivityEvent.ConceptExplained event) {
        withUser(event.userId(), user ->
                xpService.awardXp(user, null, null, XpService.XP_EXPLANATION_VIEWED,
                        "EXPLANATION_VIEWED", event.explanationId().toString()));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onQuizAttemptCompleted(LearningActivityEvent.QuizAttemptCompleted event) {
        withUser(event.userId(), user -> {
            String quizId = event.quizId().toString();

            xpService.awardXp(user, event.topicId(), event.topicName(),
                    XpService.XP_QUIZ_COMPLETED,
                    "QUIZ_COMPLETED", quizId);
            badgeService.checkAndAwardBadges(user);

            if (event.perfectScore()) {
                xpService.awardXp(user, event.topicId(), event.topicName(),
                        XpService.XP_QUIZ_PERFECT,
                        "QUIZ_PERFECT_SCORE", quizId);
            }
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onCompetitionCompleted(LearningActivityEvent.CompetitionCompleted event) {
        withUser(event.userId(), user -> {
            String competitionId = event.competitionId().toString();

            xpService.awardXp(user, null, null, XpService.XP_COMPETITION_COMPLETED,
                    "COMPETITION_COMPLETED", competitionId);

            if (event.perfectScore()) {
                xpService.awardXp(user, null, null, XpService.XP_COMPETITION_PERFECT,
                        "COMPETITION_PERFECT", competitionId);
            }
        });
    }

    /**
     * The event carries an id rather than a {@code User}: the publisher's persistence
     * context is gone by the time this runs, so the entity is re-read here.
     */
    private void withUser(UUID userId, java.util.function.Consumer<User> action) {
        userRepository.findById(userId).ifPresentOrElse(
                action,
                () -> log.warn("Skipping reward for unknown user {}", userId));
    }
}
