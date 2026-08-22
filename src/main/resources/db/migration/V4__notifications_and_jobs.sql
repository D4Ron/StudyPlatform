-- =====================================================================
-- V4 — Notifications and background jobs
--
-- Both back web features that shipped against endpoints and WebSocket
-- topics the backend never had: the notification bell
-- (/api/notifications/**, /topic/notifications/{userId}) and the global
-- task tray (/api/jobs/mine, /topic/jobs/{userId}).
--
-- Both are persisted rather than kept in memory. A WebSocket push only
-- reaches a client that happens to be connected, and both the bell and
-- the tray have to be correct after a reload or for a user who was
-- offline when the event happened.
-- =====================================================================

CREATE TABLE notifications (
    id        UUID         NOT NULL,
    user_id   UUID         NOT NULL,
    type      VARCHAR(255) NOT NULL,
    title     VARCHAR(255) NOT NULL,
    message   TEXT,
    group_id  UUID,
    link_path  VARCHAR(255),
    read      BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_notifications PRIMARY KEY (id),
    CONSTRAINT ck_notifications_type CHECK (
        type IN ('GROUP_POMODORO_STARTED', 'GROUP_SESSION_SCHEDULED', 'CHAT_MENTION')),
    CONSTRAINT fk_notifications_user  FOREIGN KEY (user_id)  REFERENCES users,
    CONSTRAINT fk_notifications_group FOREIGN KEY (group_id) REFERENCES study_groups
);

CREATE INDEX ix_notifications_group ON notifications (group_id);

-- The bell always reads one user's newest notifications.
CREATE INDEX ix_notifications_user_created ON notifications (user_id, created_at DESC);

CREATE TABLE jobs (
    id            UUID         NOT NULL,
    user_id       UUID         NOT NULL,
    type          VARCHAR(255) NOT NULL,
    status        VARCHAR(255) NOT NULL,
    title         VARCHAR(255) NOT NULL,
    result_id      UUID,
    result_type    VARCHAR(255),
    result_payload JSONB,
    error_message  TEXT,
    created_at     TIMESTAMP(6) WITH TIME ZONE,
    completed_at   TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_jobs PRIMARY KEY (id),
    CONSTRAINT ck_jobs_type CHECK (type IN (
        'GUIDE_GENERATION', 'QUIZ_GENERATION', 'QUIZ_FROM_GUIDE',
        'GUIDE_TRANSLATION', 'RECOMMENDATIONS')),
    CONSTRAINT ck_jobs_status CHECK (status IN ('PENDING', 'RUNNING', 'COMPLETED', 'FAILED')),
    CONSTRAINT fk_jobs_user FOREIGN KEY (user_id) REFERENCES users
);

-- The tray reads one user's newest jobs.
CREATE INDEX ix_jobs_user_created ON jobs (user_id, created_at DESC);

-- Supports failing jobs interrupted by a restart, and the nightly purge
-- of finished ones.
CREATE INDEX ix_jobs_status ON jobs (status);
CREATE INDEX ix_jobs_completed ON jobs (completed_at);
