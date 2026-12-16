-- =============================================================================
-- EventSphere Event Social Interactions (Likes, Comments & Replies, Shares) (V7)
-- =============================================================================

CREATE TABLE event_likes (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id   UUID        NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    user_id    UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version    BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT uq_event_likes_user_event UNIQUE (user_id, event_id)
);

CREATE INDEX idx_event_likes_event ON event_likes (event_id);

CREATE TABLE event_comments (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id          UUID        NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    user_id           UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    parent_comment_id UUID        REFERENCES event_comments (id) ON DELETE CASCADE,
    content           TEXT        NOT NULL,
    edited            BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version           BIGINT      NOT NULL DEFAULT 0
);

CREATE INDEX idx_event_comments_event_created ON event_comments (event_id, created_at DESC);
CREATE INDEX idx_event_comments_parent ON event_comments (parent_comment_id);

CREATE TABLE event_shares (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id   UUID        NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    user_id    UUID        REFERENCES users (id) ON DELETE SET NULL,
    channel    VARCHAR(40) NOT NULL DEFAULT 'COPY_LINK',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version    BIGINT      NOT NULL DEFAULT 0
);

CREATE INDEX idx_event_shares_event ON event_shares (event_id);
