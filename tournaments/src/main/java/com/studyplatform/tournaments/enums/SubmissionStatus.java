package com.studyplatform.tournaments.enums;

/** How far a submission has got through scoring. */
public enum SubmissionStatus {

    /** Recorded, awaiting scoring - code challenges run asynchronously. */
    PENDING,

    /** Scored automatically. */
    SCORED,

    /** Needs a person to grade it: essays and code-reading questions. */
    AWAITING_REVIEW,

    /** Scoring failed - the runner was unavailable or the answer could not be parsed. */
    FAILED
}
