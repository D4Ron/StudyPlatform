-- =====================================================================
-- V11 — Account lifecycle: password reset, password change, deletion
--
-- Three features that each had a button and no implementation. Two
-- columns on users and one on email_otps are all they need, because the
-- rest already existed: one-time codes, hashing, attempt limits, mail.
-- =====================================================================

-- Sessions are stateless JWTs, so there was no way to end one. A token
-- issued before this instant is no longer honoured — set on password
-- change, password reset and deletion. Null means nothing has been revoked.
ALTER TABLE users ADD COLUMN credentials_changed_at TIMESTAMPTZ;

-- Set when an account is deleted. The row stays, stripped of everything
-- that identifies the person, because group chat, shared notes and shared
-- documents reference it and belong to the groups as much as to them.
ALTER TABLE users ADD COLUMN deleted_at TIMESTAMPTZ;

-- One-time codes now say what they are for. Without this, a password
-- reset code would also confirm an e-mail address and the other way round,
-- and asking for a reset would cancel a verification code still in transit.
-- Every existing row was issued for verification.
ALTER TABLE email_otps
    ADD COLUMN purpose VARCHAR(20) NOT NULL DEFAULT 'VERIFY_EMAIL';

CREATE INDEX ix_email_otps_email_purpose ON email_otps (email, purpose);
