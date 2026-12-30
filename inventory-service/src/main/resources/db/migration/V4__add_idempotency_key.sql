ALTER TABLE holds ADD COLUMN idempotency_key VARCHAR(100);
ALTER TABLE holds ADD CONSTRAINT uq_holds_idempotency_key UNIQUE (idempotency_key);