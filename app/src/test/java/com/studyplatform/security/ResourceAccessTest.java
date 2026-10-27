package com.studyplatform.security;

import com.studyplatform.assessment.entity.Quiz;
import com.studyplatform.assessment.repository.QuizRepository;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.AccountType;
import com.studyplatform.core.enums.Difficulty;
import com.studyplatform.core.enums.QuizType;
import com.studyplatform.core.repository.UserRepository;
import com.studyplatform.core.security.JwtTokenProvider;
import com.studyplatform.jobs.repository.JobRepository;
import com.studyplatform.study.dto.stats.StudySessionRequest;
import com.studyplatform.study.entity.Document;
import com.studyplatform.study.entity.Topic;
import com.studyplatform.study.repository.DocumentRepository;
import com.studyplatform.study.repository.StudySessionRepository;
import com.studyplatform.study.repository.TopicRepository;
import com.studyplatform.study.service.StatsService;
import com.studyplatform.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Resources that belong to one student, reached through endpoints that take an id.
 *
 * <p>Every one of these was reachable before. None of them showed up as a failing
 * feature, because the owner's own use of each endpoint worked perfectly — an
 * authorization gap only appears when somebody else uses the same id. So each test
 * here is written from the other person's side.
 */
class ResourceAccessTest extends AbstractIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtTokenProvider tokens;
    @Autowired private UserRepository users;
    @Autowired private DocumentRepository documents;
    @Autowired private TopicRepository topics;
    @Autowired private QuizRepository quizzes;
    @Autowired private JobRepository jobs;
    @Autowired private StatsService statsService;
    @Autowired private StudySessionRepository sessions;

    private User owner;
    private User stranger;

    @BeforeEach
    void setUp() {
        owner = save("owner");
        stranger = save("stranger");
    }

    private User save(String prefix) {
        return users.save(User.builder()
                .email(prefix + "-" + UUID.randomUUID() + "@example.com")
                .passwordHash("x").firstName("Test").lastName(prefix)
                .accountType(AccountType.STUDENT).emailVerified(true).build());
    }

    private String bearer(User user) {
        return "Bearer " + tokens.generateAccessToken(user.getId(), user.getEmail());
    }

    private Document privateDocument(User uploader) {
        return documents.save(Document.builder()
                .uploadedBy(uploader)
                .filename("notes-de-cours.pdf")
                .contentType("application/pdf")
                .storageKey("test/" + UUID.randomUUID())
                .fileSize(1024)
                .uploadedAt(Instant.now())
                .build());
    }

    private Topic topic(User user) {
        return topics.save(Topic.builder()
                .user(user).name("Bases de données").specificity("SQL")
                .createdAt(Instant.now()).updatedAt(Instant.now())
                .build());
    }

    private int jobsFor(User user) {
        return jobs.findRecent(user.getId(), PageRequest.of(0, 50)).size();
    }

    @Test
    @DisplayName("a guide cannot be generated from another student's private document")
    void guideFromAnotherStudentsDocumentIsRefused() throws Exception {
        Document theirs = privateDocument(owner);

        mockMvc.perform(post("/api/guides/generate")
                        .header("Authorization", bearer(stranger))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"topic":"SQL","expertiseLevel":"BEGINNER","documentId":"%s"}
                                """.formatted(theirs.getId())))
                .andExpect(status().isForbidden());

        assertThat(jobsFor(stranger))
                .as("the refusal comes on the request, not as a background job that fails later")
                .isZero();
    }

    @Test
    @DisplayName("the uploader can still generate from their own document")
    void guideFromOwnDocumentIsQueued() throws Exception {
        Document mine = privateDocument(owner);

        mockMvc.perform(post("/api/guides/generate")
                        .header("Authorization", bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"topic":"SQL","expertiseLevel":"BEGINNER","documentId":"%s"}
                                """.formatted(mine.getId())))
                .andExpect(status().isAccepted());
    }

    @Test
    @DisplayName("a guide cannot be filed under another student's topic")
    void guideUnderAnotherStudentsTopicIsRefused() throws Exception {
        Topic theirs = topic(owner);

        mockMvc.perform(post("/api/guides/generate")
                        .header("Authorization", bearer(stranger))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"topic":"SQL","expertiseLevel":"BEGINNER","topicId":"%s"}
                                """.formatted(theirs.getId())))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("another student's quiz cannot be submitted, so its score cannot be probed")
    void submittingAnotherStudentsQuizIsRefused() throws Exception {
        Quiz theirs = quizzes.save(Quiz.builder()
                .user(owner).title("SQL").topic("SQL")
                .difficulty(Difficulty.EASY).quizType(QuizType.STANDARD)
                .questionCount(1)
                .questions("""
                        [{"question":"?","options":["A","B"],"correctAnswer":"A"}]""")
                .createdAt(Instant.now())
                .build());

        mockMvc.perform(post("/api/quizzes/submit")
                        .header("Authorization", bearer(stranger))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quizId":"%s","answers":[{"questionIndex":0,"selectedAnswer":"A"}],
                                 "timeTakenSeconds":5}
                                """.formatted(theirs.getId())))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("a study session is logged, but not against someone else's topic")
    void sessionDropsAForeignTopic() {
        Topic theirs = topic(owner);

        StudySessionRequest request = new StudySessionRequest();
        request.setStartTime(Instant.now().minus(30, ChronoUnit.MINUTES));
        request.setEndTime(Instant.now());
        request.setTopicId(theirs.getId());
        request.setFocusScore(80);
        statsService.logSession(stranger, request);

        assertThat(sessions.findByUserIdAndDeletedFalseOrderByStartTimeDesc(stranger.getId()))
                .singleElement()
                .satisfies(s -> assertThat(s.getTopic())
                        .as("the session counts; the borrowed topic does not come with it")
                        .isNull());
    }

    @Test
    @DisplayName("the AI debug endpoints no longer exist")
    void aiTestEndpointsAreGone() throws Exception {
        for (String path : new String[] {"/api/ai/test/guide", "/api/ai/test/explain",
                                         "/api/ai/test/quiz"}) {
            mockMvc.perform(post(path)
                            .header("Authorization", bearer(stranger))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isNotFound());
        }
    }
}
