package com.studyplatform.service;

import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.AccountType;
import com.studyplatform.core.enums.Difficulty;
import com.studyplatform.core.enums.QuizType;
import com.studyplatform.core.repository.UserRepository;
import com.studyplatform.core.spi.GamificationLookup;
import com.studyplatform.assessment.dto.quiz.GenerateQuizRequest;
import com.studyplatform.assessment.dto.quiz.QuizResponse;
import com.studyplatform.assessment.dto.quiz.SubmitQuizRequest;
import com.studyplatform.assessment.repository.QuizAttemptRepository;
import com.studyplatform.gamification.repository.XpLogRepository;
import com.studyplatform.gamification.service.XpService;
import com.studyplatform.gamification.service.BadgeService;
import com.studyplatform.support.AbstractIntegrationTest;
import com.studyplatform.support.StubAiConfiguration.StubClaudeClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import com.studyplatform.assessment.entity.Quiz;
import com.studyplatform.assessment.service.QuizService;
import com.studyplatform.study.dto.explanation.ExplainConceptRequest;
import com.studyplatform.study.service.ExplanationService;

/**
 * Rewards used to be awarded by direct calls from the features that triggered them.
 * They now travel as domain events consumed by {@link GamificationListener}, which is
 * what allows gamification to become its own module.
 *
 * <p>That changed both <em>who</em> decides a reward and <em>when</em> it is applied —
 * after the triggering transaction commits, rather than inside it — so the observable
 * behaviour is worth pinning down.
 */
class GamificationEventsTest extends AbstractIntegrationTest {

    private static final String TWO_QUESTION_QUIZ = """
            {"title":"Quiz de test","questions":[
              {"question":"Q1","correctAnswer":"A","points":10},
              {"question":"Q2","correctAnswer":"B","points":10}
            ]}""";

    @Autowired private QuizService quizService;
    @Autowired private ExplanationService explanationService;
    @Autowired private UserRepository userRepository;
    @Autowired private XpLogRepository xpLogRepository;
    @Autowired private BadgeService badgeService;
    @Autowired private QuizAttemptRepository attemptRepository;
    @Autowired private GamificationLookup gamification;
    @Autowired private StubClaudeClient ai;

    private User learner;

    @BeforeEach
    void setUp() {
        ai.reset();
        learner = userRepository.save(User.builder()
                .email("learner-" + UUID.randomUUID() + "@example.com")
                .passwordHash("x").firstName("Yao").lastName("Adjei")
                .accountType(AccountType.STUDENT).emailVerified(true).build());
    }

    private QuizResponse aQuiz() {
        ai.enqueue(TWO_QUESTION_QUIZ);

        GenerateQuizRequest request = new GenerateQuizRequest();
        request.setTopic("Algorithmes");
        request.setDifficulty(Difficulty.MEDIUM);
        request.setQuizType(QuizType.STANDARD);
        request.setQuestionCount(2);
        return quizService.generate(learner, request);
    }

    private SubmitQuizRequest answers(UUID quizId, String first, String second) {
        SubmitQuizRequest request = new SubmitQuizRequest();
        request.setQuizId(quizId);
        request.setTimeTakenSeconds(30);

        SubmitQuizRequest.AnswerSubmission a = new SubmitQuizRequest.AnswerSubmission();
        a.setQuestionIndex(0);
        a.setSelectedAnswer(first);

        SubmitQuizRequest.AnswerSubmission b = new SubmitQuizRequest.AnswerSubmission();
        b.setQuestionIndex(1);
        b.setSelectedAnswer(second);

        request.setAnswers(List.of(a, b));
        return request;
    }

    @Test
    void completingAQuizAwardsXpThroughTheEvent() {
        UUID quizId = aQuiz().getId();

        quizService.submit(learner, answers(quizId, "A", "WRONG"));

        assertThat(xpLogRepository.getTotalXpByUserId(learner.getId()))
                .as("the listener runs after the attempt commits, so XP must still land")
                .isEqualTo(XpService.XP_QUIZ_COMPLETED);
    }

    @Test
    void aPerfectScoreEarnsTheBonusOnTopOfTheBaseAward() {
        UUID quizId = aQuiz().getId();

        quizService.submit(learner, answers(quizId, "A", "B"));

        assertThat(xpLogRepository.getTotalXpByUserId(learner.getId()))
                .as("gamification, not the quiz code, decides a perfect score is worth more")
                .isEqualTo(XpService.XP_QUIZ_COMPLETED + XpService.XP_QUIZ_PERFECT);
    }

    @Test
    void completingAQuizAwardsTheFirstQuizBadge() {
        UUID quizId = aQuiz().getId();

        quizService.submit(learner, answers(quizId, "A", "B"));

        // Read through the service rather than the repository: UserBadge.badge is a
        // lazy association, and there is no open session out here.
        assertThat(badgeService.getAllBadgesForUser(learner.getId()))
                .filteredOn(badge -> badge.getCode().equals("FIRST_QUIZ"))
                .singleElement()
                .satisfies(badge -> assertThat(badge.isEarned()).isTrue());
    }

    @Test
    void explainingAConceptAwardsXp() {
        ai.enqueue("""
                {"concept":"Récursivité","explanation":"...","examples":[]}""");

        var request = new com.studyplatform.study.dto.explanation.ExplainConceptRequest();
        request.setConcept("Récursivité");
        request.setDetailLevel(com.studyplatform.core.enums.DetailLevel.SHORT);

        explanationService.explain(learner, request);

        assertThat(xpLogRepository.getTotalXpByUserId(learner.getId()))
                .isEqualTo(XpService.XP_EXPLANATION_VIEWED);
    }

    @Test
    void theQuizAttemptSurvivesEvenIfNoRewardApplies() {
        UUID quizId = aQuiz().getId();

        quizService.submit(learner, answers(quizId, "A", "B"));

        assertThat(attemptRepository.countByUserId(learner.getId()))
                .as("a reward is a consequence of the attempt, never a precondition")
                .isEqualTo(1);
    }

    @Test
    void levelIsReadableThroughTheKernelPort() {
        assertThat(gamification.levelFor(learner.getId()))
                .as("callers depend on the port, not on BadgeService")
                .isEqualTo(1);

        UUID quizId = aQuiz().getId();
        quizService.submit(learner, answers(quizId, "A", "B"));

        assertThat(gamification.levelFor(learner.getId())).isGreaterThanOrEqualTo(1);
    }
}
