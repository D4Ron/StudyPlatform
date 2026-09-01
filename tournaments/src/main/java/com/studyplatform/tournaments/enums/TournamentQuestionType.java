package com.studyplatform.tournaments.enums;

/**
 * Kinds of tournament question.
 *
 * <p>These match the {@code aiTypes} list the web's tournament authoring screen offers,
 * and each carries a different {@code payload} shape - see {@code TournamentQuestion}.
 */
public enum TournamentQuestionType {

    /** Multiple choice. Auto-scored against the recorded answer. */
    MCQ,

    /** True or false. Auto-scored. */
    TRUE_FALSE,

    /** A code snippet shown as text, answered in prose. Needs a human or AI to score. */
    CODE_IMAGE,

    /** Free-form written answer. Needs a human or AI to score. */
    ESSAY,

    /**
     * Code written in the browser and run against test cases.
     *
     * <p>The only type that executes what an entrant submits, which is why it is gated
     * behind its own feature flag and a sandboxed runner.
     */
    CODE_CHALLENGE
}
