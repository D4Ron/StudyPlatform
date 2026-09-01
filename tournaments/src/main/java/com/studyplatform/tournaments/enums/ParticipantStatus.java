package com.studyplatform.tournaments.enums;

/** Where an entrant stands in a tournament. */
public enum ParticipantStatus {

    /** Joined but has not answered anything yet. */
    REGISTERED,

    /** Has submitted at least one answer. */
    ACTIVE,

    /** Left voluntarily. Their submissions stay, but they drop off the leaderboard. */
    WITHDRAWN,

    /** Removed by an organiser. Same effect as withdrawal, different reason. */
    DISQUALIFIED
}
