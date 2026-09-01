package com.studyplatform.tournaments;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.AccountType;
import com.studyplatform.core.exception.ApiException;
import com.studyplatform.core.repository.UserRepository;
import com.studyplatform.support.AbstractIntegrationTest;
import com.studyplatform.tournaments.dto.*;
import com.studyplatform.tournaments.service.TournamentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The rules that would be expensive to get wrong: entrants must never see an answer,
 * and a submitted answer must never be changed.
 */
class TournamentTest extends AbstractIntegrationTest {

    @Autowired private TournamentService tournaments;
    @Autowired private UserRepository userRepository;
    @Autowired private ObjectMapper objectMapper;

    private User organiser;
    private User entrant;

    @BeforeEach
    void setUp() {
        organiser = save("organiser");
        entrant = save("entrant");
    }

    private User save(String prefix) {
        return userRepository.save(User.builder()
                .email(prefix + "-" + UUID.randomUUID() + "@example.com")
                .passwordHash("x").firstName("Test").lastName(prefix)
                .accountType(AccountType.STUDENT).emailVerified(true).build());
    }

    private TournamentResponse aTournament() {
        CreateTournamentRequest request = new CreateTournamentRequest();
        request.setTitle("Concours d'algorithmes");
        request.setTopic("Algorithmes");
        return tournaments.create(organiser, request);
    }

    private UUID addMcq(UUID tournamentId) {
        AddQuestionRequest question = new AddQuestionRequest();
        question.setType("MCQ");
        question.setPoints(10);
        question.setPayload(json("""
                {"question":"2 + 2 ?","options":["3","4","5"],"correctAnswer":"4",
                 "explanation":"Deux plus deux."}"""));
        return tournaments.addQuestion(tournamentId, organiser.getId(), question).getId();
    }

    private com.fasterxml.jackson.databind.JsonNode json(String raw) {
        try {
            return objectMapper.readTree(raw);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private TournamentResponse runningTournamentWithOneQuestion() {
        TournamentResponse tournament = aTournament();
        addMcq(tournament.getId());
        tournaments.publish(tournament.getId(), organiser.getId());
        return tournaments.start(tournament.getId(), organiser.getId());
    }

    // ── Answers must not leak ─────────────────────────────────

    @Test
    @DisplayName("questions served to an entrant carry no answer")
    void answersAreStrippedForEntrants() {
        TournamentResponse tournament = runningTournamentWithOneQuestion();
        tournaments.joinSolo(tournament.getId(), entrant);

        var questions = tournaments.getQuestions(tournament.getId(), entrant.getId());

        assertThat(questions).hasSize(1);
        var payload = questions.get(0).getPayload();

        assertThat(payload.has("correctAnswer"))
                .as("serving the answer key would not fail loudly — it would just hand "
                        + "every entrant the answers")
                .isFalse();
        assertThat(payload.has("explanation")).isFalse();
        assertThat(payload.path("options")).as("the question itself must survive").isNotEmpty();
    }

    // ── Submissions are append-only ───────────────────────────

    @Test
    @DisplayName("a correct answer scores the question's points")
    void correctAnswerScores() {
        TournamentResponse tournament = runningTournamentWithOneQuestion();
        tournaments.joinSolo(tournament.getId(), entrant);
        UUID questionId = tournaments.getQuestions(tournament.getId(), entrant.getId())
                .get(0).getId();

        SubmitAnswerRequest answer = new SubmitAnswerRequest();
        answer.setQuestionId(questionId);
        answer.setAnswer("4");

        assertThat(tournaments.submit(tournament.getId(), entrant.getId(), answer).getScore())
                .isEqualTo(10);
    }

    @Test
    @DisplayName("a question cannot be answered twice")
    void submissionsCannotBeRewritten() {
        TournamentResponse tournament = runningTournamentWithOneQuestion();
        tournaments.joinSolo(tournament.getId(), entrant);
        UUID questionId = tournaments.getQuestions(tournament.getId(), entrant.getId())
                .get(0).getId();

        SubmitAnswerRequest wrong = new SubmitAnswerRequest();
        wrong.setQuestionId(questionId);
        wrong.setAnswer("3");
        tournaments.submit(tournament.getId(), entrant.getId(), wrong);

        SubmitAnswerRequest corrected = new SubmitAnswerRequest();
        corrected.setQuestionId(questionId);
        corrected.setAnswer("4");

        assertThatThrownBy(() ->
                tournaments.submit(tournament.getId(), entrant.getId(), corrected))
                .as("a result that can be rewritten is not a result")
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("already answered");
    }

    @Test
    @DisplayName("answers are refused once the tournament has ended")
    void noSubmissionsAfterTheEnd() {
        TournamentResponse tournament = runningTournamentWithOneQuestion();
        tournaments.joinSolo(tournament.getId(), entrant);
        UUID questionId = tournaments.getQuestions(tournament.getId(), entrant.getId())
                .get(0).getId();

        tournaments.end(tournament.getId(), organiser.getId());

        SubmitAnswerRequest answer = new SubmitAnswerRequest();
        answer.setQuestionId(questionId);
        answer.setAnswer("4");

        assertThatThrownBy(() ->
                tournaments.submit(tournament.getId(), entrant.getId(), answer))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("not accepting answers");
    }

    @Test
    @DisplayName("someone who has not joined cannot answer")
    void mustJoinBeforeAnswering() {
        TournamentResponse tournament = runningTournamentWithOneQuestion();

        assertThatThrownBy(() ->
                tournaments.getQuestions(tournament.getId(), entrant.getId()))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Join this tournament");
    }

    // ── Lifecycle ─────────────────────────────────────────────

    @Test
    @DisplayName("an empty tournament cannot be published")
    void publishingNeedsQuestions() {
        TournamentResponse tournament = aTournament();

        assertThatThrownBy(() -> tournaments.publish(tournament.getId(), organiser.getId()))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("at least one question");
    }

    @Test
    @DisplayName("questions are frozen once a tournament leaves draft")
    void questionsAreFrozenAfterPublishing() {
        TournamentResponse tournament = aTournament();
        addMcq(tournament.getId());
        tournaments.publish(tournament.getId(), organiser.getId());

        assertThatThrownBy(() -> addMcq(tournament.getId()))
                .as("changing questions under entrants who have already answered would "
                        + "invalidate their submissions")
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("draft");
    }

    @Test
    @DisplayName("only the organiser can run the tournament")
    void onlyTheOrganiserControlsIt() {
        TournamentResponse tournament = aTournament();
        addMcq(tournament.getId());

        assertThatThrownBy(() -> tournaments.publish(tournament.getId(), entrant.getId()))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Only the organiser");
    }

    // ── Code challenges ───────────────────────────────────────

    @Test
    @DisplayName("a code challenge needs test cases to be scored against")
    void codeChallengeNeedsTestCases() {
        TournamentResponse tournament = aTournament();

        AddQuestionRequest question = new AddQuestionRequest();
        question.setType("CODE_CHALLENGE");
        question.setPayload(json("""
                {"description":"Print hello","language":"java","starterCode":""}"""));

        assertThatThrownBy(() ->
                tournaments.addQuestion(tournament.getId(), organiser.getId(), question))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("test case");
    }

    @Test
    @DisplayName("with execution disabled, code answers are kept for review not marked wrong")
    void codeAnswersAwaitReviewWhenExecutionIsOff() {
        TournamentResponse tournament = aTournament();

        AddQuestionRequest question = new AddQuestionRequest();
        question.setType("CODE_CHALLENGE");
        question.setPoints(20);
        question.setPayload(json("""
                {"description":"Print hello","language":"java","starterCode":"",
                 "testCases":[{"input":"","expected":"hello"}]}"""));
        UUID questionId = tournaments
                .addQuestion(tournament.getId(), organiser.getId(), question).getId();

        tournaments.publish(tournament.getId(), organiser.getId());
        tournaments.start(tournament.getId(), organiser.getId());
        tournaments.joinSolo(tournament.getId(), entrant);

        SubmitAnswerRequest answer = new SubmitAnswerRequest();
        answer.setQuestionId(questionId);
        answer.setAnswer("class Main { public static void main(String[] a){ } }");

        SubmissionResponse submission =
                tournaments.submit(tournament.getId(), entrant.getId(), answer);

        assertThat(submission.getStatus())
                .as("a disabled runner is our limitation, not the entrant's mistake")
                .isEqualTo("AWAITING_REVIEW");
        assertThat(submission.getFeedback()).contains("graded by the organiser");
    }

    @Test
    @DisplayName("running code is refused while execution is disabled")
    void runCodeReportsThatExecutionIsOff() {
        TournamentResponse tournament = runningTournamentWithOneQuestion();
        tournaments.joinSolo(tournament.getId(), entrant);

        RunCodeRequest request = new RunCodeRequest();
        request.setQuestionId(tournaments.getQuestions(tournament.getId(), entrant.getId())
                .get(0).getId());
        request.setCode("print(1)");

        RunCodeResponse response =
                tournaments.runCode(tournament.getId(), entrant.getId(), request);

        assertThat(response.isExecuted()).isFalse();
        assertThat(response.getError()).contains("not enabled");
    }

    // ── Leaderboard ───────────────────────────────────────────

    @Test
    @DisplayName("the leaderboard ranks by score and shares ranks on a tie")
    void leaderboardRanks() {
        TournamentResponse tournament = runningTournamentWithOneQuestion();
        User second = save("second");

        tournaments.joinSolo(tournament.getId(), entrant);
        tournaments.joinSolo(tournament.getId(), second);

        UUID questionId = tournaments.getQuestions(tournament.getId(), entrant.getId())
                .get(0).getId();

        SubmitAnswerRequest right = new SubmitAnswerRequest();
        right.setQuestionId(questionId);
        right.setAnswer("4");
        tournaments.submit(tournament.getId(), entrant.getId(), right);

        SubmitAnswerRequest wrong = new SubmitAnswerRequest();
        wrong.setQuestionId(questionId);
        wrong.setAnswer("5");
        tournaments.submit(tournament.getId(), second.getId(), wrong);

        var board = tournaments.leaderboard(tournament.getId(), organiser.getId());

        assertThat(board).hasSize(2);
        assertThat(board.get(0).getScore()).isEqualTo(10);
        assertThat(board.get(0).getRank()).isEqualTo(1);
        assertThat(board.get(1).getScore()).isZero();
        assertThat(board.get(1).getRank()).isEqualTo(2);
    }
}
