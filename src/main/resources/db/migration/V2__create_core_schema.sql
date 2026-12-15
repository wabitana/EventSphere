-- =============================================================================
-- EventSphere Core PostgreSQL Schema (Phase 3)
-- Conventions:
--   - UUID primary keys
--   - All timestamps stored as TIMESTAMPTZ in UTC
--   - Monetary values stored as NUMERIC(19, 4) with explicit ISO-4217 currency
--   - Optimistic locking version column on all mutable tables
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. USERS & ORGANIZER PROFILES
-- -----------------------------------------------------------------------------
CREATE TABLE users (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email                 VARCHAR(255) NOT NULL,
    password_hash         VARCHAR(255) NOT NULL,
    full_name             VARCHAR(150) NOT NULL,
    phone                 VARCHAR(32),
    role                  VARCHAR(30)  NOT NULL CHECK (role IN ('SUPER_ADMIN', 'ORGANIZER', 'ATTENDEE', 'EVENT_STAFF')),
    status                VARCHAR(30)  NOT NULL CHECK (status IN ('ACTIVE', 'SUSPENDED', 'PENDING_VERIFICATION')),
    email_verified        BOOLEAN      NOT NULL DEFAULT FALSE,
    email_verified_at     TIMESTAMPTZ,
    failed_login_attempts INTEGER      NOT NULL DEFAULT 0 CHECK (failed_login_attempts >= 0),
    locked_until          TIMESTAMPTZ,
    last_login_at         TIMESTAMPTZ,
    created_at            TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version               BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_users_email UNIQUE (email)
);

CREATE INDEX idx_users_role_status ON users (role, status);

CREATE TABLE organizer_profiles (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id           UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    organization_name VARCHAR(200) NOT NULL,
    bio               TEXT,
    website_url       VARCHAR(500),
    contact_email     VARCHAR(255),
    contact_phone     VARCHAR(32),
    approval_status   VARCHAR(30)  NOT NULL CHECK (approval_status IN ('PENDING', 'APPROVED', 'REJECTED')),
    reviewed_by       UUID         REFERENCES users (id) ON DELETE SET NULL,
    reviewed_at       TIMESTAMPTZ,
    rejection_reason  VARCHAR(500),
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version           BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_organizer_profiles_user UNIQUE (user_id)
);

CREATE INDEX idx_organizer_profiles_status ON organizer_profiles (approval_status);

-- -----------------------------------------------------------------------------
-- 2. AUTH TOKENS (REFRESH ROTATION & EMAIL/PASSWORD ACTION TOKENS)
-- -----------------------------------------------------------------------------
CREATE TABLE refresh_tokens (
    id                     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    family_id              UUID         NOT NULL,
    token_hash             VARCHAR(128) NOT NULL,
    expires_at             TIMESTAMPTZ  NOT NULL,
    revoked_at             TIMESTAMPTZ,
    replaced_by_token_hash VARCHAR(128),
    user_agent             VARCHAR(500),
    ip_address             VARCHAR(64),
    created_at             TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at             TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version                BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_refresh_tokens_hash UNIQUE (token_hash)
);

CREATE INDEX idx_refresh_tokens_user ON refresh_tokens (user_id);
CREATE INDEX idx_refresh_tokens_family ON refresh_tokens (family_id);
CREATE INDEX idx_refresh_tokens_expires ON refresh_tokens (expires_at);

CREATE TABLE auth_action_tokens (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_type VARCHAR(30)  NOT NULL CHECK (token_type IN ('EMAIL_VERIFICATION', 'PASSWORD_RESET')),
    token_hash VARCHAR(128) NOT NULL,
    expires_at TIMESTAMPTZ  NOT NULL,
    used_at    TIMESTAMPTZ,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version    BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_auth_action_tokens_hash UNIQUE (token_hash)
);

CREATE INDEX idx_auth_action_tokens_user_type ON auth_action_tokens (user_id, token_type);

-- -----------------------------------------------------------------------------
-- 3. CATEGORIES & VENUES
-- -----------------------------------------------------------------------------
CREATE TABLE categories (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name        VARCHAR(100) NOT NULL,
    slug        VARCHAR(120) NOT NULL,
    description VARCHAR(500),
    icon_name   VARCHAR(60),
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version     BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_categories_name UNIQUE (name),
    CONSTRAINT uq_categories_slug UNIQUE (slug)
);

CREATE TABLE venues (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name         VARCHAR(200) NOT NULL,
    address_line VARCHAR(300) NOT NULL,
    city         VARCHAR(100) NOT NULL,
    country      VARCHAR(100) NOT NULL,
    postal_code  VARCHAR(30),
    latitude     NUMERIC(10, 7),
    longitude    NUMERIC(10, 7),
    capacity     INTEGER      NOT NULL CHECK (capacity > 0),
    timezone     VARCHAR(64)  NOT NULL DEFAULT 'UTC',
    created_by   UUID         REFERENCES users (id) ON DELETE SET NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version      BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX idx_venues_city_country ON venues (city, country);

-- -----------------------------------------------------------------------------
-- 4. EVENTS & TICKET TYPES
-- -----------------------------------------------------------------------------
CREATE TABLE events (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organizer_id          UUID         NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    category_id           UUID         NOT NULL REFERENCES categories (id) ON DELETE RESTRICT,
    venue_id              UUID         NOT NULL REFERENCES venues (id) ON DELETE RESTRICT,
    title                 VARCHAR(200) NOT NULL,
    slug                  VARCHAR(220) NOT NULL,
    description           TEXT         NOT NULL,
    cover_image_url       VARCHAR(500),
    start_at              TIMESTAMPTZ  NOT NULL,
    end_at                TIMESTAMPTZ  NOT NULL,
    registration_deadline TIMESTAMPTZ  NOT NULL,
    timezone              VARCHAR(64)  NOT NULL DEFAULT 'UTC',
    status                VARCHAR(30)  NOT NULL CHECK (status IN ('DRAFT', 'PENDING_APPROVAL', 'PUBLISHED', 'REJECTED', 'CANCELLED', 'COMPLETED')),
    rejection_reason      VARCHAR(500),
    featured              BOOLEAN      NOT NULL DEFAULT FALSE,
    total_capacity        INTEGER      NOT NULL CHECK (total_capacity > 0),
    currency              VARCHAR(3)   NOT NULL DEFAULT 'ETB',
    published_at          TIMESTAMPTZ,
    moderated_by          UUID         REFERENCES users (id) ON DELETE SET NULL,
    moderated_at          TIMESTAMPTZ,
    created_at            TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version               BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_events_slug UNIQUE (slug),
    CONSTRAINT chk_events_dates CHECK (end_at > start_at),
    CONSTRAINT chk_events_reg_deadline CHECK (registration_deadline <= end_at)
);

CREATE INDEX idx_events_status_start ON events (status, start_at);
CREATE INDEX idx_events_category_status ON events (category_id, status);
CREATE INDEX idx_events_organizer_status ON events (organizer_id, status);
CREATE INDEX idx_events_featured ON events (featured, status) WHERE featured = TRUE;

CREATE TABLE ticket_types (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id           UUID           NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    category_type      VARCHAR(30)    NOT NULL CHECK (category_type IN ('REGULAR', 'VIP', 'EARLY_BIRD', 'STUDENT', 'FREE')),
    name               VARCHAR(120)   NOT NULL,
    description        VARCHAR(500),
    price              NUMERIC(19, 4) NOT NULL CHECK (price >= 0),
    currency           VARCHAR(3)     NOT NULL DEFAULT 'ETB',
    total_quantity     INTEGER        NOT NULL CHECK (total_quantity > 0),
    available_quantity INTEGER        NOT NULL CHECK (available_quantity >= 0 AND available_quantity <= total_quantity),
    sale_start_at      TIMESTAMPTZ    NOT NULL,
    sale_end_at        TIMESTAMPTZ    NOT NULL,
    max_per_order      INTEGER        NOT NULL CHECK (max_per_order > 0),
    active             BOOLEAN        NOT NULL DEFAULT TRUE,
    created_at         TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    version            BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT uq_ticket_types_event_name UNIQUE (event_id, name),
    CONSTRAINT chk_ticket_types_sale_window CHECK (sale_end_at > sale_start_at)
);

CREATE INDEX idx_ticket_types_event ON ticket_types (event_id, active);

-- -----------------------------------------------------------------------------
-- 5. BOOKINGS, BOOKING ITEMS & IDEMPOTENCY RECORDS
-- -----------------------------------------------------------------------------
CREATE TABLE bookings (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    booking_reference   VARCHAR(40)    NOT NULL,
    attendee_id         UUID           NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    event_id            UUID           NOT NULL REFERENCES events (id) ON DELETE RESTRICT,
    status              VARCHAR(30)    NOT NULL CHECK (status IN ('PENDING', 'CONFIRMED', 'EXPIRED', 'CANCELLED', 'REFUNDED')),
    gross_amount        NUMERIC(19, 4) NOT NULL CHECK (gross_amount >= 0),
    platform_fee_amount NUMERIC(19, 4) NOT NULL DEFAULT 0 CHECK (platform_fee_amount >= 0),
    net_amount          NUMERIC(19, 4) NOT NULL CHECK (net_amount >= 0),
    currency            VARCHAR(3)     NOT NULL DEFAULT 'ETB',
    idempotency_key     VARCHAR(128),
    expires_at          TIMESTAMPTZ,
    confirmed_at        TIMESTAMPTZ,
    cancelled_at        TIMESTAMPTZ,
    cancellation_reason VARCHAR(500),
    created_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    version             BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT uq_bookings_reference UNIQUE (booking_reference),
    CONSTRAINT uq_bookings_attendee_idempotency UNIQUE (attendee_id, idempotency_key)
);

CREATE INDEX idx_bookings_attendee_created ON bookings (attendee_id, created_at DESC);
CREATE INDEX idx_bookings_event_status ON bookings (event_id, status);
CREATE INDEX idx_bookings_pending_expires ON bookings (status, expires_at) WHERE status = 'PENDING';

CREATE TABLE booking_items (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    booking_id     UUID           NOT NULL REFERENCES bookings (id) ON DELETE CASCADE,
    ticket_type_id UUID           NOT NULL REFERENCES ticket_types (id) ON DELETE RESTRICT,
    quantity       INTEGER        NOT NULL CHECK (quantity > 0),
    unit_price     NUMERIC(19, 4) NOT NULL CHECK (unit_price >= 0),
    subtotal       NUMERIC(19, 4) NOT NULL CHECK (subtotal >= 0),
    currency       VARCHAR(3)     NOT NULL DEFAULT 'ETB',
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    version        BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT uq_booking_items_booking_ticket UNIQUE (booking_id, ticket_type_id)
);

CREATE INDEX idx_booking_items_ticket_type ON booking_items (ticket_type_id);

CREATE TABLE idempotency_records (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    scope           VARCHAR(80)  NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL,
    request_hash    VARCHAR(128) NOT NULL,
    status          VARCHAR(20)  NOT NULL CHECK (status IN ('IN_PROGRESS', 'COMPLETED', 'FAILED')),
    response_status INTEGER,
    response_body   TEXT,
    expires_at      TIMESTAMPTZ  NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version         BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_idempotency_user_scope_key UNIQUE (user_id, scope, idempotency_key)
);

CREATE INDEX idx_idempotency_expires ON idempotency_records (expires_at);

-- -----------------------------------------------------------------------------
-- 6. PAYMENTS, TRANSACTIONS & WEBHOOK REPLAY PROTECTION
-- -----------------------------------------------------------------------------
CREATE TABLE payments (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    booking_id          UUID           NOT NULL REFERENCES bookings (id) ON DELETE RESTRICT,
    user_id             UUID           NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    provider            VARCHAR(40)    NOT NULL CHECK (provider IN ('SANDBOX', 'CHAPA', 'TELEBIRR')),
    payment_reference   VARCHAR(100)   NOT NULL,
    provider_reference  VARCHAR(150),
    checkout_url        VARCHAR(1000),
    amount              NUMERIC(19, 4) NOT NULL CHECK (amount >= 0),
    platform_fee_amount NUMERIC(19, 4) NOT NULL DEFAULT 0 CHECK (platform_fee_amount >= 0),
    refunded_amount     NUMERIC(19, 4) NOT NULL DEFAULT 0 CHECK (refunded_amount >= 0),
    currency            VARCHAR(3)     NOT NULL DEFAULT 'ETB',
    status              VARCHAR(30)    NOT NULL CHECK (status IN ('INITIALIZED', 'PENDING', 'SUCCEEDED', 'FAILED', 'REFUNDED', 'PARTIALLY_REFUNDED')),
    idempotency_key     VARCHAR(128),
    paid_at             TIMESTAMPTZ,
    failure_reason      VARCHAR(500),
    created_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    version             BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT uq_payments_reference UNIQUE (payment_reference),
    CONSTRAINT uq_payments_provider_reference UNIQUE (provider_reference),
    CONSTRAINT uq_payments_user_idempotency UNIQUE (user_id, idempotency_key)
);

CREATE INDEX idx_payments_booking ON payments (booking_id);
CREATE INDEX idx_payments_status_created ON payments (status, created_at DESC);

CREATE TABLE payment_transactions (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    payment_id         UUID           NOT NULL REFERENCES payments (id) ON DELETE CASCADE,
    transaction_type   VARCHAR(30)    NOT NULL CHECK (transaction_type IN ('INITIALIZE', 'VERIFY', 'WEBHOOK', 'REFUND', 'RECONCILE')),
    status             VARCHAR(30)    NOT NULL,
    amount             NUMERIC(19, 4) NOT NULL CHECK (amount >= 0),
    currency           VARCHAR(3)     NOT NULL DEFAULT 'ETB',
    provider_reference VARCHAR(150),
    gateway_message    VARCHAR(500),
    created_at         TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    version            BIGINT         NOT NULL DEFAULT 0
);

CREATE INDEX idx_payment_transactions_payment ON payment_transactions (payment_id, created_at);

CREATE TABLE payment_webhook_events (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    provider          VARCHAR(40)  NOT NULL CHECK (provider IN ('SANDBOX', 'CHAPA', 'TELEBIRR')),
    provider_event_id VARCHAR(150) NOT NULL,
    payment_reference VARCHAR(100),
    signature_valid   BOOLEAN      NOT NULL,
    processed         BOOLEAN      NOT NULL DEFAULT FALSE,
    received_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version           BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_webhook_provider_event UNIQUE (provider, provider_event_id)
);

-- -----------------------------------------------------------------------------
-- 7. DIGITAL TICKETS, QR TOKENS, STAFF ASSIGNMENTS & CHECK-IN LOGS
-- -----------------------------------------------------------------------------
CREATE TABLE issued_tickets (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    booking_id      UUID         NOT NULL REFERENCES bookings (id) ON DELETE RESTRICT,
    booking_item_id UUID         NOT NULL REFERENCES booking_items (id) ON DELETE RESTRICT,
    event_id        UUID         NOT NULL REFERENCES events (id) ON DELETE RESTRICT,
    ticket_type_id  UUID         NOT NULL REFERENCES ticket_types (id) ON DELETE RESTRICT,
    attendee_id     UUID         NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    ticket_serial   VARCHAR(40)  NOT NULL,
    qr_token_hash   VARCHAR(128) NOT NULL,
    qr_payload      VARCHAR(512) NOT NULL,
    status          VARCHAR(30)  NOT NULL CHECK (status IN ('VALID', 'USED', 'CANCELLED', 'REFUNDED')),
    issued_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    checked_in_at   TIMESTAMPTZ,
    checked_in_by   UUID         REFERENCES users (id) ON DELETE SET NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version         BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_issued_tickets_serial UNIQUE (ticket_serial),
    CONSTRAINT uq_issued_tickets_token_hash UNIQUE (qr_token_hash),
    CONSTRAINT uq_issued_tickets_qr_payload UNIQUE (qr_payload)
);

CREATE INDEX idx_issued_tickets_attendee ON issued_tickets (attendee_id, status);
CREATE INDEX idx_issued_tickets_booking ON issued_tickets (booking_id);
CREATE INDEX idx_issued_tickets_event_status ON issued_tickets (event_id, status);

CREATE TABLE event_staff_assignments (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id      UUID        NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    staff_user_id UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    assigned_by   UUID        NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    active        BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version       BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT uq_event_staff_assignment UNIQUE (event_id, staff_user_id)
);

CREATE INDEX idx_event_staff_user ON event_staff_assignments (staff_user_id, active);

CREATE TABLE checkin_logs (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    issued_ticket_id   UUID         REFERENCES issued_tickets (id) ON DELETE SET NULL,
    event_id           UUID         NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    staff_user_id      UUID         NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    scanned_token_hash VARCHAR(128) NOT NULL,
    result             VARCHAR(40)  NOT NULL CHECK (result IN ('SUCCESS', 'ALREADY_USED', 'INVALID', 'CANCELLED', 'REFUNDED', 'WRONG_EVENT', 'UNAUTHORIZED')),
    notes              VARCHAR(500),
    scanned_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version            BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX idx_checkin_logs_event_scanned ON checkin_logs (event_id, scanned_at DESC);
CREATE INDEX idx_checkin_logs_staff ON checkin_logs (staff_user_id, scanned_at DESC);

-- -----------------------------------------------------------------------------
-- 8. REVIEWS, NOTIFICATIONS & PLATFORM SETTINGS
-- -----------------------------------------------------------------------------
CREATE TABLE reviews (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id    UUID        NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    attendee_id UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    rating      INTEGER     NOT NULL CHECK (rating BETWEEN 1 AND 5),
    comment     TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version     BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT uq_reviews_event_attendee UNIQUE (event_id, attendee_id)
);

CREATE INDEX idx_reviews_event ON reviews (event_id, created_at DESC);

CREATE TABLE notifications (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id           UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    notification_type VARCHAR(50)  NOT NULL,
    channel           VARCHAR(20)  NOT NULL CHECK (channel IN ('IN_APP', 'EMAIL', 'BOTH')),
    title             VARCHAR(200) NOT NULL,
    message           TEXT         NOT NULL,
    reference_type    VARCHAR(50),
    reference_id      UUID,
    is_read           BOOLEAN      NOT NULL DEFAULT FALSE,
    read_at           TIMESTAMPTZ,
    email_sent_at     TIMESTAMPTZ,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version           BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX idx_notifications_user_unread ON notifications (user_id, is_read, created_at DESC);

CREATE TABLE platform_settings (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    setting_key   VARCHAR(100) NOT NULL,
    setting_value VARCHAR(500) NOT NULL,
    description   VARCHAR(500),
    updated_by    UUID         REFERENCES users (id) ON DELETE SET NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version       BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_platform_settings_key UNIQUE (setting_key)
);
