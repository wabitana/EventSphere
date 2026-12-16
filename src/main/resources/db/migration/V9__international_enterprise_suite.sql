-- =============================================================================
-- EventSphere International & Enterprise Platform Suite (V9)
-- Hybrid/Virtual Streams, Languages, Accessibility, Sponsors, Live Polls,
-- Event Resources, Attendee Networking, Organizer Payouts, and System Audit Logs
-- =============================================================================

ALTER TABLE events
    ADD COLUMN event_format        VARCHAR(20)  NOT NULL DEFAULT 'IN_PERSON',
    ADD COLUMN stream_url          VARCHAR(500),
    ADD COLUMN stream_platform     VARCHAR(60),
    ADD COLUMN event_language      VARCHAR(32)  NOT NULL DEFAULT 'en',
    ADD COLUMN age_restriction     VARCHAR(32)  NOT NULL DEFAULT 'ALL_AGES',
    ADD COLUMN dress_code          VARCHAR(80),
    ADD COLUMN tags                VARCHAR(500),
    ADD COLUMN refund_policy       TEXT,
    ADD COLUMN accessibility_notes TEXT,
    ADD COLUMN views_count         BIGINT       NOT NULL DEFAULT 0;

CREATE TABLE event_sponsors (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id    UUID         NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    name        VARCHAR(160) NOT NULL,
    tier        VARCHAR(40)  NOT NULL DEFAULT 'GOLD',
    logo_url    VARCHAR(500),
    website_url VARCHAR(500),
    tagline     VARCHAR(250),
    sort_order  INTEGER      NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version     BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX idx_event_sponsors_event ON event_sponsors (event_id, sort_order ASC);

CREATE TABLE event_polls (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id    UUID         NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    question    VARCHAR(300) NOT NULL,
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version     BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX idx_event_polls_event ON event_polls (event_id, created_at DESC);

CREATE TABLE event_poll_options (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    poll_id     UUID         NOT NULL REFERENCES event_polls (id) ON DELETE CASCADE,
    label       VARCHAR(200) NOT NULL,
    votes_count BIGINT       NOT NULL DEFAULT 0,
    sort_order  INTEGER      NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version     BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX idx_poll_options_poll ON event_poll_options (poll_id, sort_order ASC);

CREATE TABLE event_poll_votes (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    poll_id    UUID        NOT NULL REFERENCES event_polls (id) ON DELETE CASCADE,
    option_id  UUID        NOT NULL REFERENCES event_poll_options (id) ON DELETE CASCADE,
    user_id    UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version    BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT uq_event_poll_votes_user UNIQUE (poll_id, user_id)
);

CREATE TABLE event_resources (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id      UUID         NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    title         VARCHAR(200) NOT NULL,
    description   VARCHAR(500),
    resource_type VARCHAR(40)  NOT NULL DEFAULT 'SLIDES',
    resource_url  VARCHAR(500) NOT NULL,
    attendee_only BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version       BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX idx_event_resources_event ON event_resources (event_id, created_at DESC);

CREATE TABLE organizer_payout_requests (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organizer_id    UUID           NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    amount          NUMERIC(12, 2) NOT NULL,
    currency        VARCHAR(8)     NOT NULL DEFAULT 'ETB',
    payout_method   VARCHAR(40)    NOT NULL,
    account_details VARCHAR(400)   NOT NULL,
    status          VARCHAR(30)    NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED', 'PAID', 'REJECTED')),
    reference_code  VARCHAR(120),
    admin_notes     VARCHAR(500),
    reviewed_by     UUID           REFERENCES users (id) ON DELETE SET NULL,
    reviewed_at     TIMESTAMPTZ,
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    version         BIGINT         NOT NULL DEFAULT 0
);

CREATE INDEX idx_payouts_organizer_created ON organizer_payout_requests (organizer_id, created_at DESC);
CREATE INDEX idx_payouts_status_created ON organizer_payout_requests (status, created_at DESC);

CREATE TABLE event_networking_profiles (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id     UUID         NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    user_id      UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    headline     VARCHAR(160) NOT NULL,
    company      VARCHAR(150),
    linkedin_url VARCHAR(500),
    interests    VARCHAR(300),
    looking_for  VARCHAR(120),
    visible      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version      BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_networking_event_user UNIQUE (event_id, user_id)
);

CREATE INDEX idx_networking_event ON event_networking_profiles (event_id, created_at DESC);

CREATE TABLE audit_logs (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_id      UUID         REFERENCES users (id) ON DELETE SET NULL,
    actor_email   VARCHAR(255) NOT NULL,
    actor_role    VARCHAR(40)  NOT NULL,
    action        VARCHAR(80)  NOT NULL,
    resource_type VARCHAR(60)  NOT NULL,
    resource_id   VARCHAR(100),
    summary       VARCHAR(500) NOT NULL,
    ip_address    VARCHAR(64),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version       BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX idx_audit_logs_created ON audit_logs (created_at DESC);
CREATE INDEX idx_audit_logs_action ON audit_logs (action, created_at DESC);
