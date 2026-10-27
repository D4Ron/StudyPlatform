package com.studyplatform.assessment.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyplatform.ai.AiService;
import com.studyplatform.assessment.dto.quiz.*;
import com.studyplatform.assessment.entity.Quiz;
import com.studyplatform.assessment.entity.QuizAttempt;
import com.studyplatform.core.spi.StudyGuideLookup;
import com.studyplatform.core.event.LearningActivityEvent;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.Difficulty;
import com.studyplatform.core.enums.ExpertiseLevel;
import com.studyplatform.core.enums.QuizType;
import com.studyplatform.core.exception.ApiException;
import com.studyplatform.assessment.repository.QuizAttemptRepository;
import com.studyplatform.assessment.repository.QuizRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class QuizService {

    private final QuizRepository quizRepository;
    private final QuizAttemptRepository attemptRepository;
    private final StudyGuideLookup studyGuides;
    private final AiService aiService;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public QuizResponse generate(User user, GenerateQuizRequest request) {
        String guideContent = null;

        if (request.getGuideId() != null) {
            guideContent = studyGuides.find(request.getGuideId())
                    .orElseThrow(() -> ApiException.notFound("Guide not found"))
                    .content();
        }

        log.info("Generating quiz for user {} — topic: {}, difficulty: {}, count: {}",
                user.getEmail(), request.getTopic(), request.getDifficulty(), request.getQuestionCount());

        JsonNode quizJson = aiService.generateQuiz(
                request.getTopic(),
                request.getDifficulty(),
                request.getQuizType(),
                request.getQuestionCount(),
                guideContent);

        String title = quizJson.has("title")
                ? quizJson.get("title").asText()
                : request.getTopic() + " Quiz";

        int actualCount = quizJson.has("questions")
                ? quizJson.get("questions").size()
                : request.getQuestionCount();

        Quiz quiz = Quiz.builder()
                .user(user)
                .guideId(request.getGuideId())
                .title(title)
                .topic(request.getTopic())
                .difficulty(request.getDifficulty())
                .quizType(request.getQuizType())
                .questionCount(actualCount)
                .questions(quizJson.toString())
                .build();

        quiz = quizRepository.save(quiz);
        log.info("Quiz saved: {} ({})", quiz.getTitle(), quiz.getId());

        return toFullResponse(quiz);
    }

    /**
     * Builds a quiz from an existing guide, inferring topic and difficulty from it so
     * the caller only needs the guide id.
     */
    @Transactional
    public QuizResponse generateFromGuide(User user, UUID guideId) {
        var guide = studyGuides.find(guideId)
                .orElseThrow(() -> ApiException.notFound("Guide not found"));

        if (!guide.ownerId().equals(user.getId())) {
            throw ApiException.forbidden("You can only build quizzes from your own guides.");
        }

        GenerateQuizRequest request = new GenerateQuizRequest();
        request.setTopic(guide.topicName() != null ? guide.topicName() : guide.title());
        request.setQuizType(QuizType.TOPIC_BASED);
        request.setDifficulty(difficultyFor(guide.expertiseLevel()));
        request.setQuestionCount(15);
        request.setGuideId(guideId);

        return generate(user, request);
    }

    /** Maps the guide's expertise level onto a sensible starting difficulty. */
    private Difficulty difficultyFor(ExpertiseLevel level) {
        if (level == null) {
            return Difficulty.MEDIUM;
        }
        return switch (level) {
            case BEGINNER -> Difficulty.EASY;
            case INTERMEDIATE -> Difficulty.MEDIUM;
            case PROFESSIONAL -> Difficulty.HARD;
        };
    }

    @Transactional
    public QuizAttemptResponse submit(User user, SubmitQuizRequest request) {
        return submit(user, request, null);
    }

    /**
     * Records an attempt.
     *
     * @param attemptId supplied when the attempt was taken offline and is arriving over
     *                  sync, so the row keeps the identity the device gave it and a
     *                  retried upload is recognisable as the same attempt rather than a
     *                  second one. Null for an online submission, where {@code
     *                  @PrePersist} assigns it.
     *
     * <p>Sync deliberately comes through here rather than building its own row. Scoring
     * is done from the quiz on the server, never from what the client claims it scored —
     * a device that could report its own score could report any score — and the XP event
     * has to be published on exactly the same terms, or the same quiz would be worth
     * different amounts depending on whether the student had signal.
     */
    @Transactional
    public QuizAttemptResponse submit(User user, SubmitQuizRequest request, UUID attemptId) {
        Quiz quiz = quizRepository.findById(request.getQuizId())
                .orElseThrow(() -> ApiException.notFound("Quiz not found"));

        // Quizzes are private to the student who generated them — reading one is
        // already refused to anyone else. Submitting was not. The score that comes back
        // is an oracle — answer one question at a time and watch it move — and the
        // attempt was written into the owner's quiz history as if they had taken it.
        if (!quiz.getUser().getId().equals(user.getId())) {
            throw ApiException.forbidden("You do not have access to this quiz");
        }

        JsonNode questionsNode;
        try {
            JsonNode root = objectMapper.readTree(quiz.getQuestions());
            questionsNode = root.has("questions") ? root.get("questions") : root;
        } catch (Exception e) {
            throw ApiException.badRequest("Invalid quiz data");
        }

        int correctCount = 0;
        int totalPoints = 0;
        int earnedPoints = 0;

        for (SubmitQuizRequest.AnswerSubmission answer : request.getAnswers()) {
            if (answer.getQuestionIndex() >= questionsNode.size()) continue;

            JsonNode question = questionsNode.get(answer.getQuestionIndex());
            int points = question.has("points") ? question.get("points").asInt() : 10;
            totalPoints += points;

            String correctAnswer = question.has("correctAnswer")
                    ? question.get("correctAnswer").asText() : "";

            if (correctAnswer.equalsIgnoreCase(answer.getSelectedAnswer())) {
                correctCount++;
                earnedPoints += points;
            }
        }

        if (totalPoints == 0) totalPoints = 1;

        QuizAttempt attempt = QuizAttempt.builder()
                .id(attemptId)
                .user(user)
                .quiz(quiz)
                .score(earnedPoints)
                .totalPoints(totalPoints)
                .correctCount(correctCount)
                .totalQuestions(questionsNode.size())
                .answers(objectMapper.valueToTree(request.getAnswers()).toString())
                .timeTakenSeconds(request.getTimeTakenSeconds())
                .build();

        attempt = attemptRepository.save(attempt);

        var guide = quiz.getGuideId() == null
                ? java.util.Optional.<StudyGuideLookup.GuideSnapshot>empty()
                : studyGuides.find(quiz.getGuideId());

        // Report what happened; gamification decides what it is worth.
        eventPublisher.publishEvent(new LearningActivityEvent.QuizAttemptCompleted(
                user.getId(), quiz.getId(),
                guide.map(StudyGuideLookup.GuideSnapshot::topicId).orElse(null),
                guide.map(StudyGuideLookup.GuideSnapshot::topicName).orElse(null),
                correctCount == questionsNode.size()));

        log.info("Quiz attempt: {} scored {}/{} ({}%)", user.getEmail(),
                earnedPoints, totalPoints, (earnedPoints * 100 / totalPoints));

        return toAttemptResponse(attempt);
    }

    public List<QuizListResponse> listByUser(UUID userId) {
        return quizRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toListResponse)
                .toList();
    }

    public QuizResponse getById(UUID quizId, UUID userId) {
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> ApiException.notFound("Quiz not found"));
        if (!quiz.getUser().getId().equals(userId)) {
            throw ApiException.forbidden("You do not have access to this quiz");
        }
        return toFullResponse(quiz);
    }

    public List<QuizAttemptResponse> getAttempts(UUID quizId, UUID userId) {
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> ApiException.notFound("Quiz not found"));
        if (!quiz.getUser().getId().equals(userId)) {
            throw ApiException.forbidden("You do not have access to this quiz");
        }
        return attemptRepository.findByQuizIdOrderByCompletedAtDesc(quizId).stream()
                .map(this::toAttemptResponse)
                .toList();
    }

    public List<QuizAttemptResponse> getMyAttempts(UUID userId) {
        return attemptRepository.findByUserIdOrderByCompletedAtDesc(userId).stream()
                .map(this::toAttemptResponse)
                .toList();
    }

    @Transactional
    public void delete(UUID quizId, UUID userId) {
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> ApiException.notFound("Quiz not found"));
        if (!quiz.getUser().getId().equals(userId)) {
            throw ApiException.forbidden("You do not have access to this quiz");
        }
        quizRepository.delete(quiz);
    }

    private QuizResponse toFullResponse(Quiz quiz) {
        JsonNode questionsNode;
        try { questionsNode = objectMapper.readTree(quiz.getQuestions()); }
        catch (Exception e) { questionsNode = objectMapper.createObjectNode(); }

        return QuizResponse.builder()
                .id(quiz.getId())
                .title(quiz.getTitle())
                .topic(quiz.getTopic())
                .difficulty(quiz.getDifficulty().name())
                .quizType(quiz.getQuizType().name())
                .questionCount(quiz.getQuestionCount())
                .questions(questionsNode)
                .guideId(quiz.getGuideId())
                .createdAt(quiz.getCreatedAt())
                .build();
    }

    private QuizListResponse toListResponse(Quiz quiz) {
        return QuizListResponse.builder()
                .id(quiz.getId())
                .title(quiz.getTitle())
                .topic(quiz.getTopic())
                .difficulty(quiz.getDifficulty().name())
                .quizType(quiz.getQuizType().name())
                .questionCount(quiz.getQuestionCount())
                .createdAt(quiz.getCreatedAt())
                .build();
    }

    private QuizAttemptResponse toAttemptResponse(QuizAttempt attempt) {
        JsonNode answersNode;
        try { answersNode = objectMapper.readTree(attempt.getAnswers()); }
        catch (Exception e) { answersNode = objectMapper.createObjectNode(); }

        double pct = attempt.getTotalPoints() > 0
                ? (attempt.getScore() * 100.0 / attempt.getTotalPoints()) : 0;

        return QuizAttemptResponse.builder()
                .id(attempt.getId())
                .quizId(attempt.getQuiz().getId())
                .quizTitle(attempt.getQuiz().getTitle())
                .score(attempt.getScore())
                .totalPoints(attempt.getTotalPoints())
                .correctCount(attempt.getCorrectCount())
                .totalQuestions(attempt.getTotalQuestions())
                .percentageScore(Math.round(pct * 10.0) / 10.0)
                .answers(answersNode)
                .timeTakenSeconds(attempt.getTimeTakenSeconds())
                .completedAt(attempt.getCompletedAt())
                .build();
    }
}
