-- =====================================================================
-- V6 — Tournaments
--
-- Replaces the old competitions tables. Those held every question in a
-- single jsonb blob on the competition row, which made it impossible to
-- reference a question from a submission, delete one, or score answers
-- individually — and the web client had already been written against a
-- richer model with teams, invite tokens and live scoring.
--
-- competitions/competition_entries are dropped rather than migrated: the
-- web never called those endpoints, so nothing was ever created through
-- them. Dropping is only safe because of that; a deployment with real
-- competition data would need the jsonb questions unpacked into
-- tournament_questions first.
-- =====================================================================

CREATE TABLE tournaments (
    id            UUID         NOT NULL,
    created_by    UUID         NOT NULL,
    title         VARCHAR(255) NOT NULL,
    description   TEXT,
    topic         VARCHAR(255),
    group_id      UUID,
    invite_token  VARCHAR(255) NOT NULL UNIQUE,
    status        VARCHAR(255) NOT NULL,
    teams_allowed BOOLEAN      NOT NULL DEFAULT FALSE,
    start_date    TIMESTAMP(6) WITH TIME ZONE,
    end_date      TIMESTAMP(6) WITH TIME ZONE,
    version       BIGINT       NOT NULL DEFAULT 0,
    created_at    TIMESTAMP(6) WITH TIME ZONE,
    updated_at    TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_tournaments PRIMARY KEY (id),
    CONSTRAINT ck_tournaments_status CHECK (
        status IN ('DRAFT', 'SCHEDULED', 'ONGOING', 'COMPLETED', 'CANCELLED')),
    CONSTRAINT fk_tournaments_created_by FOREIGN KEY (created_by) REFERENCES users,
    CONSTRAINT fk_tournaments_group      FOREIGN KEY (group_id)   REFERENCES study_groups
);

CREATE INDEX ix_tournaments_created_by ON tournaments (created_by);
CREATE INDEX ix_tournaments_group      ON tournaments (group_id);

-- Discovery lists open tournaments by status, soonest first.
CREATE INDEX ix_tournaments_status_start ON tournaments (status, start_date);

CREATE TABLE tournament_teams (
    id            UUID         NOT NULL,
    tournament_id UUID         NOT NULL,
    name          VARCHAR(255) NOT NULL,
    join_code     VARCHAR(255) NOT NULL UNIQUE,
    captain_id    UUID         NOT NULL,
    created_at    TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_tournament_teams PRIMARY KEY (id),
    CONSTRAINT fk_tournament_teams_tournament
        FOREIGN KEY (tournament_id) REFERENCES tournaments
);

CREATE INDEX ix_tournament_teams_tournament ON tournament_teams (tournament_id);

CREATE TABLE tournament_participants (
    id            UUID         NOT NULL,
    tournament_id UUID         NOT NULL,
    user_id       UUID         NOT NULL,
    team_id       UUID,
    status        VARCHAR(255) NOT NULL,
    joined_at     TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_tournament_participants PRIMARY KEY (id),
    -- One entry per person per tournament.
    CONSTRAINT uq_tournament_participants UNIQUE (tournament_id, user_id),
    CONSTRAINT ck_tournament_participants_status CHECK (
        status IN ('REGISTERED', 'ACTIVE', 'WITHDRAWN', 'DISQUALIFIED')),
    CONSTRAINT fk_tournament_participants_tournament
        FOREIGN KEY (tournament_id) REFERENCES tournaments,
    CONSTRAINT fk_tournament_participants_user FOREIGN KEY (user_id) REFERENCES users,
    CONSTRAINT fk_tournament_participants_team
        FOREIGN KEY (team_id) REFERENCES tournament_teams
);

CREATE INDEX ix_tournament_participants_user ON tournament_participants (user_id);
CREATE INDEX ix_tournament_participants_team ON tournament_participants (team_id);

CREATE TABLE tournament_questions (
    id            UUID         NOT NULL,
    tournament_id UUID         NOT NULL,
    type          VARCHAR(255) NOT NULL,
    payload       JSONB        NOT NULL,
    points        INTEGER      NOT NULL DEFAULT 10,
    position      INTEGER      NOT NULL DEFAULT 0,
    created_at    TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_tournament_questions PRIMARY KEY (id),
    CONSTRAINT ck_tournament_questions_type CHECK (
        type IN ('MCQ', 'TRUE_FALSE', 'CODE_IMAGE', 'ESSAY', 'CODE_CHALLENGE')),
    CONSTRAINT fk_tournament_questions_tournament
        FOREIGN KEY (tournament_id) REFERENCES tournaments
);

-- Questions are always read in order for one tournament.
CREATE INDEX ix_tournament_questions_ordered
    ON tournament_questions (tournament_id, position, created_at);

CREATE TABLE tournament_submissions (
    id             UUID         NOT NULL,
    participant_id UUID         NOT NULL,
    question_id    UUID         NOT NULL,
    answer         TEXT,
    status         VARCHAR(255) NOT NULL,
    score          INTEGER      NOT NULL DEFAULT 0,
    feedback       TEXT,
    submitted_at   TIMESTAMP(6) WITH TIME ZONE,
    scored_at      TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_tournament_submissions PRIMARY KEY (id),
    -- Append-only: one answer per question per participant, enforced here as well
    -- as in the service. A competition result that can be rewritten is not a result.
    CONSTRAINT uq_tournament_submissions UNIQUE (participant_id, question_id),
    CONSTRAINT ck_tournament_submissions_status CHECK (
        status IN ('PENDING', 'SCORED', 'AWAITING_REVIEW', 'FAILED')),
    CONSTRAINT fk_tournament_submissions_participant
        FOREIGN KEY (participant_id) REFERENCES tournament_participants,
    CONSTRAINT fk_tournament_submissions_question
        FOREIGN KEY (question_id) REFERENCES tournament_questions
);

CREATE INDEX ix_tournament_submissions_question ON tournament_submissions (question_id);

-- The leaderboard aggregates scores per participant across a tournament.
CREATE INDEX ix_tournament_submissions_participant
    ON tournament_submissions (participant_id);

-- ── Retire the superseded model ──────────────────────────────────────

DROP TABLE IF EXISTS competition_entries;
DROP TABLE IF EXISTS competitions;
