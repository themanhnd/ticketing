CREATE TABLE holds (
                       id          UUID        PRIMARY KEY,
                       event_id    BIGINT      NOT NULL,
                       status      VARCHAR(20) NOT NULL CHECK (status IN ('ACTIVE', 'CONFIRMED', 'EXPIRED')),
                       expires_at  TIMESTAMPTZ NOT NULL,
                       created_at  TIMESTAMPTZ NOT NULL
);

-- Job nhả ghế sẽ tìm: status = 'ACTIVE' AND expires_at < now()
CREATE INDEX idx_holds_status_expires ON holds (status, expires_at);

-- Ghế đang được giữ thì biết thuộc lượt giữ nào
ALTER TABLE seats ADD COLUMN hold_id UUID REFERENCES holds (id);