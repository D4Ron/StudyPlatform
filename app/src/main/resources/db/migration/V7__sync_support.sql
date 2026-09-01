-- =====================================================================
-- V7 — Offline sync support
--
-- Adds the columns a two-way sync needs to the records a device actually
-- creates or edits while offline: notes, subjects and study sessions.
-- Guides and quizzes are generated on the server and only ever pulled,
-- so they need nothing here.
--
-- Three things per table:
--   version    optimistic lock, and what a client compares to detect a
--              conflict before it overwrites someone else's edit
--   deleted    a deletion has to travel as a record rather than an
--              absence, or a device can never tell "deleted elsewhere"
--              from "not downloaded yet" and keeps the row forever
--   updated_at the pull cursor
--
-- Ids stay UUID but are now assigned by the client at creation time
-- (@PrePersist fills in server-created rows). That is what lets a record
-- made offline keep its identity through an upload instead of being
-- re-keyed - and what makes a retried upload recognisable as the same
-- record rather than a second one.
-- =====================================================================

ALTER TABLE notes
    ADD COLUMN version    BIGINT  NOT NULL DEFAULT 0,
    ADD COLUMN deleted    BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN deleted_at TIMESTAMP(6) WITH TIME ZONE;

ALTER TABLE topics
    ADD COLUMN version    BIGINT  NOT NULL DEFAULT 0,
    ADD COLUMN deleted    BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN deleted_at TIMESTAMP(6) WITH TIME ZONE,
    ADD COLUMN updated_at TIMESTAMP(6) WITH TIME ZONE;

ALTER TABLE study_sessions
    ADD COLUMN version    BIGINT  NOT NULL DEFAULT 0,
    ADD COLUMN deleted    BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN deleted_at TIMESTAMP(6) WITH TIME ZONE,
    ADD COLUMN updated_at TIMESTAMP(6) WITH TIME ZONE;

-- Existing rows have never been edited, so their update time is their
-- creation time. Leaving these null would make every one of them invisible
-- to a cursor-based pull.
UPDATE topics         SET updated_at = created_at WHERE updated_at IS NULL;
UPDATE study_sessions SET updated_at = created_at WHERE updated_at IS NULL;

-- A pull asks "what changed for this user since T", on every syncable table.
CREATE INDEX ix_notes_author_updated          ON notes (author_id, updated_at);
CREATE INDEX ix_topics_user_updated           ON topics (user_id, updated_at);
CREATE INDEX ix_study_sessions_user_updated   ON study_sessions (user_id, updated_at);

-- =====================================================================
-- Applied client operations
--
-- What makes uploads safe to retry. A phone on a poor connection
-- routinely sends a batch, never sees the reply, and sends it again;
-- without this the second attempt creates a second note.
--
-- The primary key is the client's own operation id, so exactly-once is
-- enforced by the database rather than by application logic.
-- =====================================================================

CREATE TABLE sync_operations (
    operation_id UUID         NOT NULL,
    user_id      UUID         NOT NULL,
    entity_type  VARCHAR(255) NOT NULL,
    entity_id    UUID         NOT NULL,
    applied_at   TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_sync_operations PRIMARY KEY (operation_id)
);

-- Supports the nightly purge of operations too old to be retried.
CREATE INDEX ix_sync_operations_applied ON sync_operations (applied_at);
