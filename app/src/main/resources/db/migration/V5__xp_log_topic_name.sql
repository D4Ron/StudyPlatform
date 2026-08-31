-- =====================================================================
-- V5 — Record the topic name on the XP ledger
--
-- xp_logs.topic_id was mapped as a @ManyToOne to the study feature's
-- topics table, which pointed gamification straight at study and made it
-- impossible to extract as its own module.
--
-- The name is now recorded on the entry itself. That is the right model
-- for a ledger independently of modularity: an entry records what
-- happened, and joining a live topic to render history silently rewrites
-- the past when a subject is renamed, or drops the row entirely when one
-- is deleted.
--
-- topic_id and its foreign key are kept: it is still the useful handle
-- for anything that wants to navigate forward, and referential integrity
-- costs nothing while both tables share a schema.
-- =====================================================================

ALTER TABLE xp_logs
    ADD COLUMN topic_name VARCHAR(255);

-- Backfill from the topic each entry currently points at. Rows whose topic
-- has since been deleted keep a NULL name, which is exactly what the
-- old join produced for them anyway.
UPDATE xp_logs x
SET topic_name = t.name
FROM topics t
WHERE x.topic_id = t.id;

-- The dashboard groups a learner's XP by subject.
CREATE INDEX ix_xp_logs_user_topic_name ON xp_logs (user_id, topic_name);
