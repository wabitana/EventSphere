-- =============================================================================
-- EventSphere Enterprise Features, 2FA, Contact Support, Media Uploads,
-- Batch Email Broadcasts, Event Expenses, and 24+ User Account Settings (V6)
-- =============================================================================

ALTER TABLE users
    ADD COLUMN two_factor_enabled BOOLEAN     NOT NULL DEFAULT FALSE,
    ADD COLUMN two_factor_method  VARCHAR(30) NOT NULL DEFAULT 'EMAIL_OTP',
    ADD COLUMN two_factor_secret  VARCHAR(128);

CREATE TABLE auth_two_factor_challenges (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id              UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    challenge_token_hash VARCHAR(128) NOT NULL UNIQUE,
    otp_code_hash        VARCHAR(128),
    method               VARCHAR(30)  NOT NULL,
    expires_at           TIMESTAMPTZ  NOT NULL,
    used_at              TIMESTAMPTZ,
    attempts             INTEGER      NOT NULL DEFAULT 0,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version              BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX idx_2fa_challenges_user ON auth_two_factor_challenges (user_id, created_at DESC);

CREATE TABLE user_account_settings (
    id                           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                      UUID         NOT NULL UNIQUE REFERENCES users (id) ON DELETE CASCADE,
    bio                          TEXT,
    job_title                    VARCHAR(120),
    company_name                 VARCHAR(150),
    avatar_url                   VARCHAR(500),
    website_url                  VARCHAR(500),
    city                         VARCHAR(100),
    country                      VARCHAR(100),
    preferred_language           VARCHAR(16)  NOT NULL DEFAULT 'en',
    preferred_timezone           VARCHAR(64)  NOT NULL DEFAULT 'Africa/Addis_Ababa',
    preferred_currency           VARCHAR(8)   NOT NULL DEFAULT 'ETB',
    date_format                  VARCHAR(24)  NOT NULL DEFAULT 'MMM d, yyyy',
    theme_preference             VARCHAR(16)  NOT NULL DEFAULT 'light',
    compact_ui                   BOOLEAN      NOT NULL DEFAULT FALSE,
    notify_on_login              BOOLEAN      NOT NULL DEFAULT TRUE,
    security_alerts_enabled      BOOLEAN      NOT NULL DEFAULT TRUE,
    email_notifications_enabled  BOOLEAN      NOT NULL DEFAULT TRUE,
    in_app_notifications_enabled BOOLEAN      NOT NULL DEFAULT TRUE,
    booking_emails_enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    reminder_emails_enabled      BOOLEAN      NOT NULL DEFAULT TRUE,
    reminder_hours_before        INTEGER      NOT NULL DEFAULT 24,
    marketing_emails_enabled     BOOLEAN      NOT NULL DEFAULT FALSE,
    weekly_digest_enabled        BOOLEAN      NOT NULL DEFAULT TRUE,
    profile_visible_to_public    BOOLEAN      NOT NULL DEFAULT TRUE,
    show_attendance_publicly     BOOLEAN      NOT NULL DEFAULT FALSE,
    ticket_delivery_format       VARCHAR(30)  NOT NULL DEFAULT 'QR_AND_PDF',
    auto_add_to_calendar         BOOLEAN      NOT NULL DEFAULT FALSE,
    receipt_company_name         VARCHAR(150),
    receipt_tax_id               VARCHAR(64),
    created_at                   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at                   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version                      BIGINT       NOT NULL DEFAULT 0
);

CREATE TABLE contact_messages (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      UUID         REFERENCES users (id) ON DELETE SET NULL,
    sender_name  VARCHAR(150) NOT NULL,
    sender_email VARCHAR(255) NOT NULL,
    subject      VARCHAR(200) NOT NULL,
    category     VARCHAR(60)  NOT NULL DEFAULT 'GENERAL',
    message      TEXT         NOT NULL,
    status       VARCHAR(30)  NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'IN_PROGRESS', 'RESOLVED')),
    admin_reply  TEXT,
    replied_by   UUID         REFERENCES users (id) ON DELETE SET NULL,
    replied_at   TIMESTAMPTZ,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version      BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX idx_contact_messages_status_created ON contact_messages (status, created_at DESC);

CREATE TABLE uploaded_media (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    uploader_id       UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    original_filename VARCHAR(255) NOT NULL,
    content_type      VARCHAR(100) NOT NULL,
    size_bytes        BIGINT       NOT NULL,
    data              BYTEA        NOT NULL,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version           BIGINT       NOT NULL DEFAULT 0
);

CREATE TABLE email_broadcasts (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    sender_id       UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    sender_role     VARCHAR(30)  NOT NULL,
    event_id        UUID         REFERENCES events (id) ON DELETE SET NULL,
    target_mode     VARCHAR(40)  NOT NULL,
    target_summary  VARCHAR(300) NOT NULL,
    subject         VARCHAR(200) NOT NULL,
    body            TEXT         NOT NULL,
    recipient_count INTEGER      NOT NULL DEFAULT 0,
    emailed_count   INTEGER      NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version         BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX idx_email_broadcasts_sender ON email_broadcasts (sender_id, created_at DESC);

CREATE TABLE event_expenses (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id     UUID           NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    organizer_id UUID           NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    title        VARCHAR(200)   NOT NULL,
    category     VARCHAR(60)    NOT NULL,
    amount       NUMERIC(19, 4) NOT NULL CHECK (amount >= 0),
    currency     VARCHAR(3)     NOT NULL DEFAULT 'ETB',
    notes        VARCHAR(500),
    incurred_at  TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    created_at   TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    version      BIGINT         NOT NULL DEFAULT 0
);

CREATE INDEX idx_event_expenses_event ON event_expenses (event_id, incurred_at DESC);
