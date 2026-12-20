-- КР3: теги заказов, заметки менеджера и журнал аудита.

CREATE TABLE order_tag (
    order_id INTEGER     NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    tag      VARCHAR(50) NOT NULL,
    PRIMARY KEY (order_id, tag)
);

CREATE INDEX idx_order_tag_value ON order_tag (tag);

CREATE TABLE order_note (
    id         UUID PRIMARY KEY,
    order_id   INTEGER       NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    author_id  UUID          NOT NULL REFERENCES app_user (id),
    body       VARCHAR(4000) NOT NULL,
    pinned     BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version    BIGINT        NOT NULL DEFAULT 0
);

CREATE INDEX idx_note_order ON order_note (order_id, pinned DESC, created_at DESC);

CREATE TABLE audit_event (
    id           UUID PRIMARY KEY,
    actor_id     UUID,
    actor_email  VARCHAR(254),
    event_type   VARCHAR(80)  NOT NULL,
    entity_type  VARCHAR(80),
    entity_id    UUID,
    summary      VARCHAR(1000) NOT NULL,
    correlation_id VARCHAR(100),
    ip_address   VARCHAR(64),
    user_agent   VARCHAR(500),
    occurred_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    details_json TEXT
);

CREATE INDEX idx_audit_occurred ON audit_event (occurred_at DESC);
CREATE INDEX idx_audit_actor ON audit_event (actor_email);
CREATE INDEX idx_audit_entity ON audit_event (entity_type, entity_id);
