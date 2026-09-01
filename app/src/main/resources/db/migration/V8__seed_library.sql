-- =====================================================================
-- V8 — Seed library attribution
--
-- Marks courses installed by the seeder and records where the material
-- came from.
--
-- The attribution columns are not decoration. The only sources safe to
-- ingest are CC BY and public domain, and CC BY *requires* naming the
-- source and the licence. Storing them on the row means the reader can
-- display them; a note in a seeding script would be a licence breach
-- waiting to happen.
--
-- `seed` is kept separate from `status` so the seeder can recognise its
-- own rows and refresh them on every deploy without ever touching a
-- course a teacher wrote.
-- =====================================================================

ALTER TABLE courses
    ADD COLUMN seed        BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN source_name VARCHAR(255),
    ADD COLUMN source_url  VARCHAR(255),
    ADD COLUMN licence     VARCHAR(255);

-- The seeder looks its own rows up by slug on every boot.
CREATE INDEX ix_courses_seed ON courses (seed) WHERE seed = TRUE;
