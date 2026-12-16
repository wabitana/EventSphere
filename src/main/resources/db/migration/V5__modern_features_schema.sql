-- =============================================================================
-- EventSphere Modern Features Schema Extension (V5)
-- Supports: bookmarks, waitlist, promo codes, organizer follows, event sessions,
-- event FAQs, event announcements, and peer-to-peer ticket transfers.
-- =============================================================================

CREATE TABLE event_bookmarks (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    event_id   UUID        NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version    BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT uq_event_bookmarks_user_event UNIQUE (user_id, event_id)
);

CREATE INDEX idx_event_bookmarks_user ON event_bookmarks (user_id, created_at DESC);

CREATE TABLE event_waitlist_entries (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id       UUID        NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    ticket_type_id UUID        NOT NULL REFERENCES ticket_types (id) ON DELETE CASCADE,
    user_id        UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    notified_at    TIMESTAMPTZ,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version        BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT uq_waitlist_tier_user UNIQUE (ticket_type_id, user_id)
);

CREATE INDEX idx_waitlist_event_created ON event_waitlist_entries (event_id, created_at ASC);

CREATE TABLE promo_codes (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id       UUID           NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    code           VARCHAR(40)    NOT NULL,
    discount_type  VARCHAR(20)    NOT NULL CHECK (discount_type IN ('PERCENTAGE', 'FIXED')),
    discount_value NUMERIC(19, 4) NOT NULL CHECK (discount_value > 0),
    max_uses       INTEGER        NOT NULL CHECK (max_uses >= 1),
    used_count     INTEGER        NOT NULL DEFAULT 0 CHECK (used_count >= 0),
    valid_until    TIMESTAMPTZ,
    active         BOOLEAN        NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    version        BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT uq_promo_codes_event_code UNIQUE (event_id, code)
);

CREATE INDEX idx_promo_codes_event ON promo_codes (event_id);

ALTER TABLE bookings
    ADD COLUMN promo_code      VARCHAR(40),
    ADD COLUMN discount_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000;

CREATE TABLE organizer_follows (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    follower_id  UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    organizer_id UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version      BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT uq_organizer_follows_pair UNIQUE (follower_id, organizer_id),
    CONSTRAINT chk_no_self_follow CHECK (follower_id <> organizer_id)
);

CREATE INDEX idx_organizer_follows_organizer ON organizer_follows (organizer_id);

CREATE TABLE event_sessions (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id      UUID         NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    title         VARCHAR(200) NOT NULL,
    speaker_name  VARCHAR(150),
    room_or_stage VARCHAR(150),
    description   TEXT,
    start_at      TIMESTAMPTZ  NOT NULL,
    end_at        TIMESTAMPTZ  NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version       BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX idx_event_sessions_event_start ON event_sessions (event_id, start_at ASC);

CREATE TABLE event_faqs (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id   UUID         NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    question   VARCHAR(500) NOT NULL,
    answer     TEXT         NOT NULL,
    sort_order INTEGER      NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version    BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX idx_event_faqs_event_order ON event_faqs (event_id, sort_order ASC);

CREATE TABLE event_announcements (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id   UUID         NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    author_id  UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    title      VARCHAR(200) NOT NULL,
    message    TEXT         NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version    BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX idx_event_announcements_event_created ON event_announcements (event_id, created_at DESC);

CREATE TABLE ticket_transfers (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    issued_ticket_id UUID        NOT NULL REFERENCES issued_tickets (id) ON DELETE CASCADE,
    from_user_id     UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    to_user_id       UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    previous_serial  VARCHAR(40) NOT NULL,
    new_serial       VARCHAR(40) NOT NULL,
    transferred_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version          BIGINT      NOT NULL DEFAULT 0
);

CREATE INDEX idx_ticket_transfers_ticket ON ticket_transfers (issued_ticket_id, transferred_at DESC);
