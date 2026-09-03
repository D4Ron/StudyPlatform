-- =====================================================================
-- V10 — Google Sign-In
--
-- Two changes, both about identity rather than convenience.
--
-- password_hash becomes nullable. An account created through Google has
-- no password and never will; the alternative is a sentinel string that
-- no bcrypt comparison can match, which works but lies — the column
-- would claim a credential exists. Nullable lets the server tell someone
-- "you signed in with Google, use that button" instead of "invalid email
-- or password", which is the difference between a helpful message and a
-- dead end.
--
-- google_subject stores Google's `sub` claim: the stable, per-account
-- identifier that never changes. Matching returning users on it rather
-- than on email matters because a Google account's email CAN change, and
-- an email-only match would hand the account to whoever holds that
-- address next. Email is used once, to link an existing password
-- account, and only when Google asserts it has verified the address.
-- =====================================================================

ALTER TABLE users
    ALTER COLUMN password_hash DROP NOT NULL;

ALTER TABLE users
    ADD COLUMN google_subject VARCHAR(255);

-- One Google account maps to at most one user. Without this a race
-- between two concurrent first sign-ins would create two accounts for
-- the same person, and only one of them would keep their work.
ALTER TABLE users
    ADD CONSTRAINT uk_users_google_subject UNIQUE (google_subject);
