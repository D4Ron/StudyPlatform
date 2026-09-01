package com.studyplatform.tournaments.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.studyplatform.tournaments.code.CodeRunner;
import com.studyplatform.tournaments.entity.TournamentQuestion;
import com.studyplatform.tournaments.enums.SubmissionStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns an answer into a score.
 *
 * <p>Separated from {@code TournamentService} because scoring is the part with real
 * rules per question type, and because code challenges reach out to a sandbox — mixing
 * that into the flow that also handles joining and publishing would make both harder to
 * follow and harder to test.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TournamentScorer {

    private final CodeRunner codeRunner;

    /** @param score points earned, capped at the question's value */
    public record Outcome(int score, SubmissionStatus status, String feedback) {}

    public Outcome score(TournamentQuestion question, String answer, JsonNode payload) {
        return switch (question.getType()) {
            case MCQ -> scoreExactMatch(question, answer, payload, "correctAnswer");
            case TRUE_FALSE -> scoreTrueFalse(question, answer, payload);
            case CODE_CHALLENGE -> scoreCodeChallenge(question, answer, payload);

            // Prose needs a person. Recorded, scored zero for now, and surfaced as
            // awaiting review rather than silently counted as wrong.
            case ESSAY, CODE_IMAGE -> new Outcome(0, SubmissionStatus.AWAITING_REVIEW,
                    "Answer recorded. This question is graded by the organiser.");
        };
    }

    private Outcome scoreExactMatch(TournamentQuestion question, String answer,
                                    JsonNode payload, String field) {
        String expected = payload.path(field).asText("");
        boolean correct = expected.equalsIgnoreCase(safe(answer).trim());

        return new Outcome(
                correct ? question.getPoints() : 0,
                SubmissionStatus.SCORED,
                correct ? "Correct" : "Incorrect");
    }

    private Outcome scoreTrueFalse(TournamentQuestion question, String answer, JsonNode payload) {
        // The authoring screen emits {"statement": ..., "isTrue": bool}.
        boolean expected = payload.path("isTrue").asBoolean(false);
        boolean given = Boolean.parseBoolean(safe(answer).trim());
        boolean correct = expected == given;

        return new Outcome(
                correct ? question.getPoints() : 0,
                SubmissionStatus.SCORED,
                correct ? "Correct" : "Incorrect");
    }

    /**
     * Runs the entrant's code against the question's test cases and awards points in
     * proportion to how many pass.
     *
     * <p>When execution is unavailable the answer is kept for review rather than marked
     * wrong: the entrant did their part, and a runner outage is not their failure.
     */
    private Outcome scoreCodeChallenge(TournamentQuestion question, String answer,
                                       JsonNode payload) {
        if (!codeRunner.isEnabled()) {
            return new Outcome(0, SubmissionStatus.AWAITING_REVIEW,
                    "Answer recorded. Automatic execution is disabled, so this will be "
                            + "graded by the organiser.");
        }

        String language = payload.path("language").asText("java");
        CodeRunner.Result result = codeRunner.run(language, safe(answer), testCasesFrom(payload));

        if (result.isError()) {
            log.warn("Code challenge {} could not be executed: {}",
                    question.getId(), result.error());
            return new Outcome(0, SubmissionStatus.AWAITING_REVIEW,
                    "Answer recorded, but it could not be run automatically: "
                            + result.error());
        }

        // Proportional rather than all-or-nothing: partial solutions are worth partial
        // credit, which is both fairer and better feedback.
        int score = result.total() == 0 ? 0
                : Math.round((float) question.getPoints() * result.passed() / result.total());

        return new Outcome(score, SubmissionStatus.SCORED,
                "%d of %d tests passed.%n%s".formatted(
                        result.passed(), result.total(), result.output()));
    }

    private List<CodeRunner.TestCase> testCasesFrom(JsonNode payload) {
        List<CodeRunner.TestCase> cases = new ArrayList<>();
        for (JsonNode node : payload.path("testCases")) {
            cases.add(new CodeRunner.TestCase(
                    node.path("input").asText(""),
                    node.path("expected").asText("")));
        }
        return cases;
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }
}
