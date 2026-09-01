package com.studyplatform.tournaments.enums;

/**
 * Lifecycle of a tournament.
 *
 * <p>The transitions are one-way and enforced in {@code TournamentService}: a draft can
 * be published, a published tournament started, a running one ended. Nothing goes
 * backwards, because participants have already answered questions by then and rewinding
 * would invalidate their submissions.
 */
public enum TournamentStatus {

    /** Being authored. Not visible to participants; questions may still change. */
    DRAFT,

    /** Visible and joinable, but not yet accepting answers. */
    SCHEDULED,

    /** Running. Answers are accepted and the leaderboard is live. */
    ONGOING,

    /** Finished. The leaderboard is final and no further submissions are taken. */
    COMPLETED,

    /** Called off before finishing. Kept rather than deleted so entrants can see why. */
    CANCELLED
}
