-- BR-213/239, api-guideline §5: key theo người gọi, giữ đúng 24 giờ; sổ tiền vẫn bất biến.
CREATE TABLE payment.receipt_idempotency (
    actor_account_code TEXT NOT NULL,
    key_hash TEXT COLLATE "C" NOT NULL,
    request_hash TEXT COLLATE "C" NOT NULL,
    receipt_code TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_payment_receipt_idempotency PRIMARY KEY (actor_account_code, key_hash),
    CONSTRAINT fk_payment_receipt_idempotency_code FOREIGN KEY (receipt_code)
        REFERENCES payment.ledger_code (code) DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT chk_payment_receipt_idempotency_actor CHECK (actor_account_code COLLATE "C" ~ '^TK-[A-Z0-9]{6}$'),
    CONSTRAINT chk_payment_receipt_idempotency_hash CHECK (
        key_hash ~ '^[0-9a-f]{64}$' AND request_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT chk_payment_receipt_idempotency_time CHECK (
        isfinite(created_at) AND isfinite(expires_at) AND expires_at = created_at + interval '24 hours')
);
