package com.studyplatform.assessment.sync;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyplatform.assessment.dto.quiz.SubmitQuizRequest;
import com.studyplatform.assessment.entity.QuizAttempt;
import com.studyplatform.assessment.repository.QuizAttemptRepository;
import com.studyplatform.assessment.service.QuizService;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.sync.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Quiz attempts taken offline.
 *
 * <p>The device scores the attempt locally so the student sees a result the moment they
 * finish — it can, because the quiz payload carries the correct answer with each
 * question. <strong>That score is not trusted here.</strong> Only the answers are read
 * off the wire; the attempt is re-scored against the quiz on the server through the same
 * {@link QuizService#submit} path an online submission takes.
 *
 * <p>Both halves of that matter. A client that could report its own score could report
 * any score, and XP is a shared leaderboard currency. And routing through the same
 * method is what guarantees a quiz is worth the same whether or not the student had
 * signal — a second scoring implementation here would drift from the first the next time
 * either changed.
 *
 * <p>Attempts are append-only: they record something that happened. There is no update
 * and no delete, so there is no conflict to resolve — only whether the server has this
 * one yet.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class QuizAttemptSyncHandler implements SyncHandler {

    private final QuizService quizService;
    private final QuizAttemptRepository attemptRepository;
    private final ObjectMapper objectMapper;

    @Override
    public String entityType() {
        return "quiz-attempt";
    }

    @Override
    public SyncResult apply(SyncOperation operation, User user) {
        return switch (operation.type()) {
            case CREATE, UPDATE -> record(operation, user);
            case DELETE -> SyncResult.rejected(operation.operationId(),
                    "A quiz attempt cannot be withdrawn.");
        };
    }

    private SyncResult record(SyncOperation operation, User user) {
        Optional<QuizAttempt> existing = attemptRepository.findById(operation.entityId());
        if (existing.isPresent()) {
            // Already recorded — the device is retrying an upload whose reply it lost.
            // The operation-id table normally catches this first; this covers the case
            // where the attempt landed under a different operation id.
            if (!existing.get().getUser().getId().equals(user.getId())) {
                return SyncResult.rejected(operation.operationId(),
                        "That attempt belongs to someone else.");
            }
            return SyncResult.duplicate(operation.operationId(), toRecord(existing.get()));
        }

        JsonNode payload = operation.payload();
        if (payload == null || !payload.hasNonNull("quizId")) {
            return SyncResult.rejected(operation.operationId(),
                    "That attempt is missing its quiz.");
        }

        UUID quizId;
        try {
            quizId = UUID.fromString(payload.get("quizId").asText());
        } catch (IllegalArgumentException e) {
            return SyncResult.rejected(operation.operationId(),
                    "That attempt is missing its quiz.");
        }

        List<SubmitQuizRequest.AnswerSubmission> answers = readAnswers(payload);
        if (answers.isEmpty()) {
            return SyncResult.rejected(operation.operationId(),
                    "That attempt has no answers.");
        }

        SubmitQuizRequest request = new SubmitQuizRequest();
        request.setQuizId(quizId);
        request.setAnswers(answers);
        request.setTimeTakenSeconds(payload.path("timeTakenSeconds").asInt(0));

        try {
            // Scored server-side, and the XP event published on exactly the same terms
            // as an online submission.
            quizService.submit(user, request, operation.entityId());
        } catch (Exception e) {
            // A quiz deleted since the attempt was taken, or a malformed payload. Either
            // way it will fail identically on every retry, so say so and let the device
            // stop asking.
            log.warn("Rejecting synced attempt {}: {}", operation.entityId(), e.getMessage());
            return SyncResult.rejected(operation.operationId(),
                    "That attempt could not be recorded: " + e.getMessage());
        }

        return attemptRepository.findById(operation.entityId())
                .map(saved -> SyncResult.applied(operation.operationId(), toRecord(saved)))
                .orElseGet(() -> SyncResult.rejected(operation.operationId(),
                        "That attempt could not be recorded."));
    }

    private List<SubmitQuizRequest.AnswerSubmission> readAnswers(JsonNode payload) {
        List<SubmitQuizRequest.AnswerSubmission> answers = new ArrayList<>();
        JsonNode node = payload.get("answers");
        if (node == null || !node.isArray()) {
            return answers;
        }

        for (JsonNode entry : node) {
            SubmitQuizRequest.AnswerSubmission answer = new SubmitQuizRequest.AnswerSubmission();
            answer.setQuestionIndex(entry.path("questionIndex").asInt(-1));
            answer.setSelectedAnswer(entry.path("selectedAnswer").asText(""));
            if (answer.getQuestionIndex() >= 0) {
                answers.add(answer);
            }
        }
        return answers;
    }

    /**
     * Attempts this user has recorded since the cursor.
     *
     * <p>{@code completedAt} is both the creation time and the update time, because an
     * attempt is never edited — which makes it a correct cursor on its own, with no
     * separate {@code updatedAt} to maintain.
     */
    @Override
    public List<SyncRecord> changedSince(User user, Instant since, int limit) {
        var page = org.springframework.data.domain.PageRequest.of(0, limit);
        List<QuizAttempt> changed = since == null
                ? attemptRepository.findByUserIdOrderByCompletedAtAsc(user.getId(), page)
                : attemptRepository.findByUserIdAndCompletedAtAfterOrderByCompletedAtAsc(
                        user.getId(), since, page);

        return changed.stream().map(this::toRecord).toList();
    }

    private SyncRecord toRecord(QuizAttempt attempt) {
        var payload = objectMapper.createObjectNode();
        payload.put("quizId", attempt.getQuiz().getId().toString());
        payload.put("quizTitle", attempt.getQuiz().getTitle());
        payload.put("score", attempt.getScore());
        payload.put("totalPoints", attempt.getTotalPoints());
        payload.put("correctCount", attempt.getCorrectCount());
        payload.put("totalQuestions", attempt.getTotalQuestions());
        payload.put("timeTakenSeconds", attempt.getTimeTakenSeconds());

        // Version 0 throughout: an attempt is never edited, so there is nothing for an
        // optimistic lock to protect.
        return new SyncRecord(entityType(), attempt.getId(), payload,
                attempt.getCompletedAt(), 0, false);
    }
}
