package com.studyplatform.sync;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.studyplatform.assessment.entity.Quiz;
import com.studyplatform.assessment.repository.QuizAttemptRepository;
import com.studyplatform.assessment.repository.QuizRepository;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.AccountType;
import com.studyplatform.core.enums.Difficulty;
import com.studyplatform.core.enums.QuizType;
import com.studyplatform.core.repository.UserRepository;
import com.studyplatform.core.sync.*;
import com.studyplatform.study.repository.StudySessionRepository;
import com.studyplatform.study.repository.TopicRepository;
import com.studyplatform.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The records a student creates while offline, beyond notes: topics, study sessions and
 * quiz attempts.
 *
 * <p>Each is a different shape of problem — a uniqueness constraint, a cross-record
 * reference, and a score that must not be taken on trust — so each is tested for the
 * thing that would actually go wrong.
 */
class OfflineRecordSyncTest extends AbstractIntegrationTest {

    @Autowired private SyncService sync;
    @Autowired private UserRepository userRepository;
    @Autowired private TopicRepository topicRepository;
    @Autowired private StudySessionRepository sessionRepository;
    @Autowired private QuizRepository quizRepository;
    @Autowired private QuizAttemptRepository attemptRepository;
    @Autowired private ObjectMapper objectMapper;

    private User owner;

    @BeforeEach
    void setUp() {
        owner = userRepository.save(User.builder()
                .email("offline-" + UUID.randomUUID() + "@example.com")
                .passwordHash("x").firstName("Test").lastName("Student")
                .accountType(AccountType.STUDENT).emailVerified(true).build());
    }

    private SyncOperation op(String type, UUID entityId, ObjectNode payload) {
        return new SyncOperation(UUID.randomUUID(), type, entityId,
                SyncOperation.Type.CREATE, payload, Instant.now());
    }

    // ── Topics ───────────────────────────────────────────────

    @Test
    @DisplayName("a topic created offline arrives with the id the device gave it")
    void topicKeepsItsId() {
        UUID topicId = UUID.randomUUID();
        ObjectNode payload = objectMapper.createObjectNode();
        payload.put("name", "Organic Chemistry");

        List<SyncResult> results = sync.push(owner, List.of(op("topic", topicId, payload)));

        assertThat(results.get(0).status()).isEqualTo(SyncResult.Status.APPLIED);
        assertThat(topicRepository.findById(topicId))
                .as("the device's id has to survive the upload, or nothing that "
                        + "referenced it locally still points at it")
                .isPresent()
                .get()
                .extracting(t -> t.getName())
                .isEqualTo("Organic Chemistry");
    }

    @Test
    @DisplayName("two devices naming the same topic offline get told, not retried forever")
    void duplicateTopicNameIsRejected() {
        ObjectNode payload = objectMapper.createObjectNode();
        payload.put("name", "Physics");

        sync.push(owner, List.of(op("topic", UUID.randomUUID(), payload)));

        // A second device created its own "Physics" while it too was offline.
        List<SyncResult> second =
                sync.push(owner, List.of(op("topic", UUID.randomUUID(), payload)));

        assertThat(second.get(0).status())
                .as("the unique constraint would refuse this on every retry, so the "
                        + "device has to be told to stop rather than looping")
                .isEqualTo(SyncResult.Status.REJECTED);
        assertThat(second.get(0).message()).contains("Physics");
    }

    @Test
    @DisplayName("a deleted topic disappears from the API but still travels as a tombstone")
    void deletedTopicIsHiddenButPullable() {
        UUID topicId = UUID.randomUUID();
        ObjectNode payload = objectMapper.createObjectNode();
        payload.put("name", "Dropped Subject");
        sync.push(owner, List.of(op("topic", topicId, payload)));

        sync.push(owner, List.of(new SyncOperation(UUID.randomUUID(), "topic", topicId,
                SyncOperation.Type.DELETE, null, Instant.now())));

        assertThat(topicRepository.findByUserIdAndDeletedFalseOrderByCreatedAtDesc(owner.getId()))
                .as("a tombstone must never come back from the API as a live topic")
                .isEmpty();

        assertThat(sync.pull(owner, null, List.of("topic"), null).getRecords())
                .as("but it must still reach the student's other devices, or they keep "
                        + "the topic forever")
                .anyMatch(r -> r.entityId().equals(topicId) && r.deleted());
    }

    // ── Study sessions ───────────────────────────────────────

    @Test
    @DisplayName("a session survives its topic being missing")
    void sessionWithoutItsTopicIsStillRecorded() {
        ObjectNode payload = objectMapper.createObjectNode();
        payload.put("startTime", Instant.now().minusSeconds(1800).toString());
        payload.put("endTime", Instant.now().toString());
        payload.put("focusScore", 4);
        // A topic id the server has never seen — its own upload failed earlier in the
        // batch, or it was created on a device that has not synced yet.
        payload.put("topicId", UUID.randomUUID().toString());

        UUID sessionId = UUID.randomUUID();
        List<SyncResult> results =
                sync.push(owner, List.of(op("study-session", sessionId, payload)));

        assertThat(results.get(0).status())
                .as("half an hour of study time must not be discarded over a missing label")
                .isEqualTo(SyncResult.Status.APPLIED);
        assertThat(sessionRepository.findById(sessionId))
                .isPresent()
                .get()
                .extracting(s -> s.getTopic())
                .isNull();
    }

    @Test
    @DisplayName("a session links to its topic when both arrive in the same batch")
    void sessionLinksToTopicFromSameBatch() {
        UUID topicId = UUID.randomUUID();
        ObjectNode topicPayload = objectMapper.createObjectNode();
        topicPayload.put("name", "Linear Algebra");

        ObjectNode sessionPayload = objectMapper.createObjectNode();
        sessionPayload.put("startTime", Instant.now().minusSeconds(600).toString());
        sessionPayload.put("topicId", topicId.toString());

        UUID sessionId = UUID.randomUUID();
        sync.push(owner, List.of(
                op("topic", topicId, topicPayload),
                op("study-session", sessionId, sessionPayload)));

        assertThat(sessionRepository.findById(sessionId))
                .isPresent()
                .get()
                .extracting(s -> s.getTopic().getId())
                .isEqualTo(topicId);
    }

    // ── Quiz attempts ────────────────────────────────────────

    private Quiz aQuiz() {
        return quizRepository.save(Quiz.builder()
                .user(owner)
                .title("Sync Quiz")
                .topic("Testing")
                .difficulty(Difficulty.EASY)
                .quizType(QuizType.STANDARD)
                .questionCount(2)
                .questions("""
                        [
                          {"questionText":"1+1","options":["A) 2","B) 3"],"correctAnswer":"A","points":10},
                          {"questionText":"2+2","options":["A) 5","B) 4"],"correctAnswer":"B","points":10}
                        ]
                        """)
                .build());
    }

    @Test
    @DisplayName("an attempt taken offline is scored by the server, not by the device")
    void attemptIsRescoredServerSide() {
        Quiz quiz = aQuiz();
        UUID attemptId = UUID.randomUUID();

        ObjectNode payload = objectMapper.createObjectNode();
        payload.put("quizId", quiz.getId().toString());
        payload.put("timeTakenSeconds", 42);
        // One right, one wrong — and a score field the device has no business setting.
        var answers = payload.putArray("answers");
        answers.addObject().put("questionIndex", 0).put("selectedAnswer", "A");
        answers.addObject().put("questionIndex", 1).put("selectedAnswer", "A");
        payload.put("score", 999);
        payload.put("correctCount", 99);

        List<SyncResult> results =
                sync.push(owner, List.of(op("quiz-attempt", attemptId, payload)));

        assertThat(results.get(0).status()).isEqualTo(SyncResult.Status.APPLIED);
        assertThat(attemptRepository.findById(attemptId))
                .isPresent()
                .get()
                .satisfies(a -> {
                    assertThat(a.getCorrectCount())
                            .as("a client that could report its own score could report "
                                    + "any score, and XP is a shared currency")
                            .isEqualTo(1);
                    assertThat(a.getScore()).isEqualTo(10);
                    assertThat(a.getTimeTakenSeconds()).isEqualTo(42);
                });
    }

    @Test
    @DisplayName("re-uploading an attempt does not record it twice")
    void attemptUploadIsIdempotent() {
        Quiz quiz = aQuiz();
        UUID attemptId = UUID.randomUUID();

        ObjectNode payload = objectMapper.createObjectNode();
        payload.put("quizId", quiz.getId().toString());
        var answers = payload.putArray("answers");
        answers.addObject().put("questionIndex", 0).put("selectedAnswer", "A");

        sync.push(owner, List.of(op("quiz-attempt", attemptId, payload)));
        // A different operation id for the same attempt — the device regenerated its
        // queue entry, so the operation-id table cannot catch this one.
        List<SyncResult> second =
                sync.push(owner, List.of(op("quiz-attempt", attemptId, payload)));

        assertThat(second.get(0).status())
                .as("a second attempt row would award the XP twice")
                .isEqualTo(SyncResult.Status.DUPLICATE);
        assertThat(attemptRepository.countByUserId(owner.getId())).isEqualTo(1);
    }

    @Test
    @DisplayName("an attempt cannot be withdrawn")
    void attemptsAreAppendOnly() {
        List<SyncResult> results = sync.push(owner, List.of(
                new SyncOperation(UUID.randomUUID(), "quiz-attempt", UUID.randomUUID(),
                        SyncOperation.Type.DELETE, null, Instant.now())));

        assertThat(results.get(0).status()).isEqualTo(SyncResult.Status.REJECTED);
    }
}
