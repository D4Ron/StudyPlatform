-- =====================================================================
-- V3 — Email verification (OTP)
--
-- The web client shipped verification screens calling /api/auth/verify-otp
-- and /api/auth/resend-otp against a backend that had no OTP at all.
--
-- Only a SHA-256 hash of each code is stored: nothing needs to read a code
-- back, and a database leak should not hand out live verification codes.
-- =====================================================================

ALTER TABLE users
    ADD COLUMN email_verified BOOLEAN NOT NULL DEFAULT FALSE;

-- Accounts that predate verification were created when it was not required.
-- Leaving them unverified would lock existing users out of their own accounts.
UPDATE users SET email_verified = TRUE;

CREATE TABLE email_otps (
    id         UUID         NOT NULL,
    user_id    UUID         NOT NULL,
    email      VARCHAR(255) NOT NULL,
    code_hash   VARCHAR(255) NOT NULL,
    expires_at  TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    consumed_at TIMESTAMP(6) WITH TIME ZONE,
    attempts   INTEGER      NOT NULL DEFAULT 0,
    created_at  TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_email_otps PRIMARY KEY (id),
    CONSTRAINT fk_email_otps_user FOREIGN KEY (user_id) REFERENCES users
);

CREATE INDEX ix_email_otps_user ON email_otps (user_id);

-- Verification looks up the newest unconsumed code for an address, and the
-- send rate limiter counts recent issues for the same address.
CREATE INDEX ix_email_otps_email_created ON email_otps (email, created_at DESC);

-- Supports the nightly purge of expired codes.
CREATE INDEX ix_email_otps_expires ON email_otps (expires_at);
