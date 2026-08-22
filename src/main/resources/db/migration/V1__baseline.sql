-- =====================================================================
-- V1 — Baseline schema
--
-- Generated from the JPA entity mappings (Hibernate 6.3, PostgreSQL
-- dialect) and then hand-tidied: constraints are given stable readable
-- names instead of Hibernate's generated hashes, and foreign-key columns
-- are indexed (PostgreSQL does not index FKs automatically, and every
-- feature query filters on them).
--
-- From this migration onward the schema is owned by Flyway.
-- spring.jpa.hibernate.ddl-auto is set to `validate`, so any entity change
-- without a matching migration fails fast at startup.
--
-- NOTE: the offline-sync columns (client-assignable ids, `version`,
-- soft-delete flags) are deliberately NOT here. They are only useful once
-- the sync engine consumes them, and the tables are empty, so adding them
-- later costs nothing. New tables introduced in Phase 1 are born with them.
-- =====================================================================

-- ── Users ────────────────────────────────────────────────────────────

CREATE TABLE users (
    id                UUID         NOT NULL,
    email             VARCHAR(255) NOT NULL UNIQUE,
    password_hash      VARCHAR(255) NOT NULL,
    first_name         VARCHAR(255) NOT NULL,
    last_name          VARCHAR(255) NOT NULL,
    account_type       VARCHAR(255) NOT NULL,
    education_level    VARCHAR(255),
    registration_mode  VARCHAR(255),
    preference_domains VARCHAR(255),
    objectives        TEXT,
    monitored_folder   VARCHAR(255),
    created_at         TIMESTAMP(6) WITH TIME ZONE,
    updated_at         TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT ck_users_account_type      CHECK (account_type IN ('STUDENT', 'TEACHER')),
    CONSTRAINT ck_users_education_level   CHECK (education_level IN ('MIDDLE_SCHOOL', 'HIGH_SCHOOL', 'UNIVERSITY')),
    CONSTRAINT ck_users_registration_mode CHECK (registration_mode IN ('SOLO', 'JOIN_GROUP', 'CREATE_GROUP'))
);

-- ── Study groups ─────────────────────────────────────────────────────

CREATE TABLE study_groups (
    id          UUID         NOT NULL,
    name        VARCHAR(255) NOT NULL,
    description VARCHAR(255),
    invite_code  VARCHAR(8)   NOT NULL UNIQUE,
    created_by  UUID         NOT NULL,
    created_at   TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_study_groups PRIMARY KEY (id),
    CONSTRAINT fk_study_groups_created_by FOREIGN KEY (created_by) REFERENCES users
);
CREATE INDEX ix_study_groups_created_by ON study_groups (created_by);

CREATE TABLE group_members (
    id       UUID         NOT NULL,
    user_id  UUID         NOT NULL,
    group_id UUID         NOT NULL,
    role     VARCHAR(255) NOT NULL,
    joined_at TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_group_members PRIMARY KEY (id),
    CONSTRAINT uq_group_members_user_group UNIQUE (user_id, group_id),
    CONSTRAINT ck_group_members_role CHECK (role IN ('ADMIN', 'MEMBER')),
    CONSTRAINT fk_group_members_user  FOREIGN KEY (user_id)  REFERENCES users,
    CONSTRAINT fk_group_members_group FOREIGN KEY (group_id) REFERENCES study_groups
);
CREATE INDEX ix_group_members_user  ON group_members (user_id);
CREATE INDEX ix_group_members_group ON group_members (group_id);

-- ── Topics & documents ───────────────────────────────────────────────

CREATE TABLE topics (
    id          UUID         NOT NULL,
    user_id     UUID         NOT NULL,
    name        VARCHAR(255) NOT NULL,
    specificity VARCHAR(255),
    created_at   TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_topics PRIMARY KEY (id),
    CONSTRAINT uq_topics_user_name UNIQUE (user_id, name),
    CONSTRAINT fk_topics_user FOREIGN KEY (user_id) REFERENCES users
);
CREATE INDEX ix_topics_user ON topics (user_id);

CREATE TABLE documents (
    id          UUID         NOT NULL,
    uploaded_by UUID         NOT NULL,
    group_id    UUID,
    filename    VARCHAR(255) NOT NULL,
    content_type VARCHAR(255) NOT NULL,
    storage_key  VARCHAR(255) NOT NULL,
    file_size    BIGINT       NOT NULL,
    summary     TEXT,
    uploaded_at  TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_documents PRIMARY KEY (id),
    CONSTRAINT fk_documents_uploaded_by FOREIGN KEY (uploaded_by) REFERENCES users,
    CONSTRAINT fk_documents_group       FOREIGN KEY (group_id)    REFERENCES study_groups
);
CREATE INDEX ix_documents_uploaded_by ON documents (uploaded_by);
CREATE INDEX ix_documents_group       ON documents (group_id);

-- ── Study guides & explanations ──────────────────────────────────────

CREATE TABLE study_guides (
    id                    UUID         NOT NULL,
    user_id               UUID         NOT NULL,
    topic_id              UUID,
    document_id           UUID,
    title                 VARCHAR(255) NOT NULL,
    content               JSONB        NOT NULL,
    expertise_level        VARCHAR(255) NOT NULL,
    specific_concept       VARCHAR(255),
    broad_overview         BOOLEAN      NOT NULL,
    total_estimated_minutes INTEGER      NOT NULL,
    created_at             TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_study_guides PRIMARY KEY (id),
    CONSTRAINT ck_study_guides_expertise CHECK (expertise_level IN ('BEGINNER', 'INTERMEDIATE', 'PROFESSIONAL')),
    CONSTRAINT fk_study_guides_user     FOREIGN KEY (user_id)     REFERENCES users,
    CONSTRAINT fk_study_guides_topic    FOREIGN KEY (topic_id)    REFERENCES topics,
    CONSTRAINT fk_study_guides_document FOREIGN KEY (document_id) REFERENCES documents
);
CREATE INDEX ix_study_guides_user     ON study_guides (user_id);
CREATE INDEX ix_study_guides_topic    ON study_guides (topic_id);
CREATE INDEX ix_study_guides_document ON study_guides (document_id);

CREATE TABLE concept_explanations (
    id          UUID         NOT NULL,
    user_id     UUID         NOT NULL,
    concept     VARCHAR(255) NOT NULL,
    content     JSONB        NOT NULL,
    detail_level VARCHAR(255) NOT NULL,
    created_at   TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_concept_explanations PRIMARY KEY (id),
    CONSTRAINT ck_concept_explanations_detail CHECK (detail_level IN ('SHORT', 'MEDIUM', 'DETAILED')),
    CONSTRAINT fk_concept_explanations_user FOREIGN KEY (user_id) REFERENCES users
);
CREATE INDEX ix_concept_explanations_user ON concept_explanations (user_id);

-- ── Quizzes ──────────────────────────────────────────────────────────

CREATE TABLE quizzes (
    id            UUID         NOT NULL,
    user_id       UUID         NOT NULL,
    guide_id      UUID,
    title         VARCHAR(255) NOT NULL,
    topic         VARCHAR(255) NOT NULL,
    questions     JSONB        NOT NULL,
    question_count INTEGER      NOT NULL,
    quiz_type      VARCHAR(255) NOT NULL,
    difficulty    VARCHAR(255) NOT NULL,
    created_at     TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_quizzes PRIMARY KEY (id),
    CONSTRAINT ck_quizzes_type       CHECK (quiz_type IN ('STANDARD', 'CUSTOM', 'TOPIC_BASED')),
    CONSTRAINT ck_quizzes_difficulty CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    CONSTRAINT fk_quizzes_user  FOREIGN KEY (user_id)  REFERENCES users,
    CONSTRAINT fk_quizzes_guide FOREIGN KEY (guide_id) REFERENCES study_guides
);
CREATE INDEX ix_quizzes_user  ON quizzes (user_id);
CREATE INDEX ix_quizzes_guide ON quizzes (guide_id);

CREATE TABLE quiz_attempts (
    id               UUID    NOT NULL,
    user_id          UUID    NOT NULL,
    quiz_id          UUID    NOT NULL,
    answers          JSONB,
    score            INTEGER NOT NULL,
    correct_count     INTEGER NOT NULL,
    total_questions   INTEGER NOT NULL,
    total_points      INTEGER NOT NULL,
    time_taken_seconds INTEGER NOT NULL,
    completed_at      TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_quiz_attempts PRIMARY KEY (id),
    CONSTRAINT fk_quiz_attempts_user FOREIGN KEY (user_id) REFERENCES users,
    CONSTRAINT fk_quiz_attempts_quiz FOREIGN KEY (quiz_id) REFERENCES quizzes
);
CREATE INDEX ix_quiz_attempts_user ON quiz_attempts (user_id);
CREATE INDEX ix_quiz_attempts_quiz ON quiz_attempts (quiz_id);

-- ── Notes, chat, sessions ────────────────────────────────────────────

CREATE TABLE notes (
    id              UUID         NOT NULL,
    author_id       UUID         NOT NULL,
    group_id        UUID,
    title           VARCHAR(255) NOT NULL,
    content         TEXT         NOT NULL,
    shared_with_group BOOLEAN      NOT NULL,
    created_at       TIMESTAMP(6) WITH TIME ZONE,
    updated_at       TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_notes PRIMARY KEY (id),
    CONSTRAINT fk_notes_author FOREIGN KEY (author_id) REFERENCES users,
    CONSTRAINT fk_notes_group  FOREIGN KEY (group_id)  REFERENCES study_groups
);
CREATE INDEX ix_notes_author ON notes (author_id);
CREATE INDEX ix_notes_group  ON notes (group_id);

CREATE TABLE chat_messages (
    id        UUID NOT NULL,
    group_id  UUID NOT NULL,
    sender_id UUID NOT NULL,
    content   TEXT NOT NULL,
    sent_at    TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_chat_messages PRIMARY KEY (id),
    CONSTRAINT fk_chat_messages_group  FOREIGN KEY (group_id)  REFERENCES study_groups,
    CONSTRAINT fk_chat_messages_sender FOREIGN KEY (sender_id) REFERENCES users
);
CREATE INDEX ix_chat_messages_group  ON chat_messages (group_id);
CREATE INDEX ix_chat_messages_sender ON chat_messages (sender_id);

CREATE TABLE study_sessions (
    id         UUID    NOT NULL,
    user_id    UUID    NOT NULL,
    topic_id   UUID,
    start_time  TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    end_time    TIMESTAMP(6) WITH TIME ZONE,
    focus_score INTEGER NOT NULL,
    activity   VARCHAR(255),
    created_at  TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_study_sessions PRIMARY KEY (id),
    CONSTRAINT fk_study_sessions_user  FOREIGN KEY (user_id)  REFERENCES users,
    CONSTRAINT fk_study_sessions_topic FOREIGN KEY (topic_id) REFERENCES topics
);
CREATE INDEX ix_study_sessions_user  ON study_sessions (user_id);
CREATE INDEX ix_study_sessions_topic ON study_sessions (topic_id);

CREATE TABLE work_sessions (
    id              UUID    NOT NULL,
    group_id        UUID    NOT NULL,
    created_by      UUID    NOT NULL,
    title           VARCHAR(255),
    scheduled_at     TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    duration_minutes INTEGER NOT NULL,
    active          BOOLEAN NOT NULL,
    created_at       TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_work_sessions PRIMARY KEY (id),
    CONSTRAINT fk_work_sessions_group      FOREIGN KEY (group_id)   REFERENCES study_groups,
    CONSTRAINT fk_work_sessions_created_by FOREIGN KEY (created_by) REFERENCES users
);
CREATE INDEX ix_work_sessions_group      ON work_sessions (group_id);
CREATE INDEX ix_work_sessions_created_by ON work_sessions (created_by);

-- ── Recommendations ──────────────────────────────────────────────────

CREATE TABLE recommendations (
    id              UUID         NOT NULL,
    user_id         UUID         NOT NULL,
    title           VARCHAR(255) NOT NULL,
    description     TEXT,
    reason          VARCHAR(255) NOT NULL,
    related_topic    VARCHAR(255),
    suggested_action VARCHAR(255) NOT NULL,
    source          VARCHAR(255) NOT NULL,
    status          VARCHAR(255),
    created_at       TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_recommendations PRIMARY KEY (id),
    CONSTRAINT fk_recommendations_user FOREIGN KEY (user_id) REFERENCES users
);
CREATE INDEX ix_recommendations_user ON recommendations (user_id);

-- ── Gamification ─────────────────────────────────────────────────────

CREATE TABLE badges (
    id          UUID         NOT NULL,
    code        VARCHAR(255) NOT NULL UNIQUE,
    name        VARCHAR(255) NOT NULL,
    description TEXT,
    category    VARCHAR(255) NOT NULL,
    condition   VARCHAR(255) NOT NULL,
    threshold   INTEGER      NOT NULL,
    xp_reward    INTEGER      NOT NULL,
    CONSTRAINT pk_badges PRIMARY KEY (id)
);

CREATE TABLE user_badges (
    id       UUID NOT NULL,
    user_id  UUID NOT NULL,
    badge_id UUID NOT NULL,
    earned_at TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_user_badges PRIMARY KEY (id),
    CONSTRAINT uq_user_badges_user_badge UNIQUE (user_id, badge_id),
    CONSTRAINT fk_user_badges_user  FOREIGN KEY (user_id)  REFERENCES users,
    CONSTRAINT fk_user_badges_badge FOREIGN KEY (badge_id) REFERENCES badges
);
CREATE INDEX ix_user_badges_user  ON user_badges (user_id);
CREATE INDEX ix_user_badges_badge ON user_badges (badge_id);

CREATE TABLE xp_logs (
    id        UUID         NOT NULL,
    user_id   UUID         NOT NULL,
    topic_id  UUID,
    source    VARCHAR(255) NOT NULL,
    source_id  VARCHAR(255),
    xp_earned  INTEGER      NOT NULL,
    earned_at  TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_xp_logs PRIMARY KEY (id),
    CONSTRAINT fk_xp_logs_user  FOREIGN KEY (user_id)  REFERENCES users,
    CONSTRAINT fk_xp_logs_topic FOREIGN KEY (topic_id) REFERENCES topics
);
CREATE INDEX ix_xp_logs_user  ON xp_logs (user_id);
CREATE INDEX ix_xp_logs_topic ON xp_logs (topic_id);

-- ── Competitions ─────────────────────────────────────────────────────
-- Superseded by the full tournament model in a later phase; kept here so
-- the baseline matches the current entity mappings exactly.

CREATE TABLE competitions (
    id            UUID         NOT NULL,
    title         VARCHAR(255) NOT NULL,
    description   TEXT,
    topic         VARCHAR(255) NOT NULL,
    start_time     TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    end_time       TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    difficulty    VARCHAR(255) NOT NULL,
    question_count INTEGER      NOT NULL,
    questions     JSONB,
    created_by    UUID,
    group_id      UUID,
    active        BOOLEAN      NOT NULL,
    created_at     TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_competitions PRIMARY KEY (id),
    CONSTRAINT fk_competitions_created_by FOREIGN KEY (created_by) REFERENCES users,
    CONSTRAINT fk_competitions_group      FOREIGN KEY (group_id)   REFERENCES study_groups
);
CREATE INDEX ix_competitions_created_by ON competitions (created_by);
CREATE INDEX ix_competitions_group      ON competitions (group_id);

CREATE TABLE competition_entries (
    id               UUID    NOT NULL,
    competition_id   UUID    NOT NULL,
    user_id          UUID    NOT NULL,
    score            INTEGER NOT NULL,
    correct_count     INTEGER NOT NULL,
    total_questions   INTEGER NOT NULL,
    total_points      INTEGER NOT NULL,
    time_taken_seconds INTEGER NOT NULL,
    completed        BOOLEAN NOT NULL,
    completed_at      TIMESTAMP(6) WITH TIME ZONE,
    joined_at         TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_competition_entries PRIMARY KEY (id),
    CONSTRAINT uq_competition_entries_competition_user UNIQUE (competition_id, user_id),
    CONSTRAINT fk_competition_entries_competition FOREIGN KEY (competition_id) REFERENCES competitions,
    CONSTRAINT fk_competition_entries_user        FOREIGN KEY (user_id)        REFERENCES users
);
CREATE INDEX ix_competition_entries_competition ON competition_entries (competition_id);
CREATE INDEX ix_competition_entries_user        ON competition_entries (user_id);

-- ── Integrations ─────────────────────────────────────────────────────

CREATE TABLE google_drive_connections (
    id           UUID NOT NULL,
    user_id      UUID NOT NULL UNIQUE,
    access_token  TEXT NOT NULL,
    refresh_token TEXT NOT NULL,
    token_expiry  TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    email        VARCHAR(255),
    connected_at  TIMESTAMP(6) WITH TIME ZONE,
    updated_at    TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_google_drive_connections PRIMARY KEY (id),
    CONSTRAINT fk_google_drive_connections_user FOREIGN KEY (user_id) REFERENCES users
);
