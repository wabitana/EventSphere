-- =============================================================================
-- EventSphere Direct Real-Time Chat System (Organizer <-> Attendees/Staff/Users) (V8)
-- =============================================================================

CREATE TABLE chat_conversations (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organizer_id         UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    participant_id       UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    event_id             UUID         REFERENCES events (id) ON DELETE SET NULL,
    subject              VARCHAR(200),
    last_message_preview VARCHAR(300),
    last_message_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version              BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_chat_conv_pair UNIQUE (organizer_id, participant_id)
);

CREATE INDEX idx_chat_conv_organizer_last ON chat_conversations (organizer_id, last_message_at DESC);
CREATE INDEX idx_chat_conv_participant_last ON chat_conversations (participant_id, last_message_at DESC);

CREATE TABLE chat_messages (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id UUID        NOT NULL REFERENCES chat_conversations (id) ON DELETE CASCADE,
    sender_id       UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    content         TEXT        NOT NULL,
    is_read         BOOLEAN     NOT NULL DEFAULT FALSE,
    read_at         TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version         BIGINT      NOT NULL DEFAULT 0
);

CREATE INDEX idx_chat_msg_conv_created ON chat_messages (conversation_id, created_at ASC);
CREATE INDEX idx_chat_msg_unread ON chat_messages (conversation_id, is_read);
