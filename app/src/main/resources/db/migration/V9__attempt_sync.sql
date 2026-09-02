-- =====================================================================
-- V9 — Quiz attempts over sync
--
-- Taking a quiz is the second thing after note-taking that a student does
-- while offline, and until now an attempt could only be recorded by an
-- online POST. The device can score one itself — the quiz payload carries
-- the correct answer with each question, which is how the take screen
-- already marks answers as you go — so an attempt made without signal is
-- now queued and uploaded later.
--
-- Unlike notes, topics and sessions, an attempt needs no version, no
-- deleted flag and no updated_at. It records something that happened: it
-- is never edited and never withdrawn, so there is no conflict to
-- resolve and nothing for an optimistic lock to protect. completed_at is
-- both its creation time and its update time, which makes it a correct
-- pull cursor on its own.
--
-- Ids move to the client, as elsewhere: the id has to exist before the
-- upload for a retry to be recognisable as the same attempt rather than
-- a second one. @PrePersist covers rows created on the server.
-- =====================================================================

-- Existing rows all have a completion time; only a row mid-insert could
-- lack one, and the pull cursor cannot see a NULL.
UPDATE quiz_attempts SET completed_at = now() WHERE completed_at IS NULL;

ALTER TABLE quiz_attempts
    ALTER COLUMN completed_at SET NOT NULL;

-- A pull asks "which attempts has this user recorded since T".
CREATE INDEX ix_quiz_attempts_user_completed
    ON quiz_attempts (user_id, completed_at);
