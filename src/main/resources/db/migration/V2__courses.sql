-- =====================================================================
-- V2 — Courses
--
-- Backs the web client's course catalog, reader, and teacher editor
-- (`/cours`, `/cours/:slug`, `/teacher/courses`), which shipped against
-- an API that did not exist yet.
--
-- `content` holds the chapter/block document produced by the editor. It
-- is stored whole as jsonb rather than decomposed into rows: the editor
-- saves it as a unit and nothing queries inside it.
--
-- As a table created after the offline-sync design was settled, this one
-- carries the sync columns from the start — `version` for optimistic
-- locking and `deleted`/`deleted_at` so removals propagate to offline
-- clients instead of records silently vanishing.
-- =====================================================================

CREATE TABLE courses (
    id            UUID         NOT NULL,
    author_id     UUID         NOT NULL,
    title         VARCHAR(255) NOT NULL,
    slug          VARCHAR(255) NOT NULL UNIQUE,
    summary       TEXT,
    domain        VARCHAR(255),
    level         VARCHAR(255),
    cover_image_url VARCHAR(255),
    content       JSONB        NOT NULL,
    status        VARCHAR(255) NOT NULL,
    view_count     INTEGER      NOT NULL DEFAULT 0,
    published_at   TIMESTAMP(6) WITH TIME ZONE,
    version       BIGINT       NOT NULL DEFAULT 0,
    deleted       BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at     TIMESTAMP(6) WITH TIME ZONE,
    created_at     TIMESTAMP(6) WITH TIME ZONE,
    updated_at     TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_courses PRIMARY KEY (id),
    CONSTRAINT ck_courses_status CHECK (status IN ('DRAFT', 'PUBLISHED')),
    CONSTRAINT ck_courses_level  CHECK (level IN ('MIDDLE_SCHOOL', 'HIGH_SCHOOL', 'UNIVERSITY')),
    CONSTRAINT fk_courses_author FOREIGN KEY (author_id) REFERENCES users
);

CREATE INDEX ix_courses_author ON courses (author_id);

-- The catalog lists published, non-deleted courses newest-first, optionally
-- filtered by domain. A partial index keeps drafts and tombstones out of it.
CREATE INDEX ix_courses_catalog
    ON courses (domain, published_at DESC)
    WHERE status = 'PUBLISHED' AND deleted = FALSE;
