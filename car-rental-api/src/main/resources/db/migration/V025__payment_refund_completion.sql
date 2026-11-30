-- BR-215: giữ đúng phong bì của tài khoản đã hiển thị cho người chuẩn bị chuyển.
CREATE TABLE payment.refund_destination_snapshot (
    reference UUID PRIMARY KEY,
    refund_due_id BIGINT NOT NULL REFERENCES payment.refund_due (id),
    destination_key_version INTEGER NOT NULL CHECK (destination_key_version > 0),
    destination_nonce TEXT NOT NULL CHECK (destination_nonce COLLATE "C" ~ '^[A-Za-z0-9+/]{16}$'),
    destination_ciphertext TEXT NOT NULL CHECK (
        length(destination_ciphertext) BETWEEN 44 AND 8192
        AND length(destination_ciphertext) % 4 = 0
        AND destination_ciphertext COLLATE "C" ~ '^[A-Za-z0-9+/]+={0,2}$'
    ),
    prepared_by_account_code TEXT NOT NULL CHECK (prepared_by_account_code COLLATE "C" ~ '^TK-[A-Z0-9]{6}$'),
    prepared_at TIMESTAMPTZ NOT NULL CHECK (isfinite(prepared_at))
);
CREATE INDEX idx_payment_refund_destination_due ON payment.refund_destination_snapshot (refund_due_id);
CREATE TRIGGER trg_payment_refund_destination_immutable
    BEFORE UPDATE OR DELETE OR TRUNCATE ON payment.refund_destination_snapshot
    FOR EACH STATEMENT EXECUTE FUNCTION payment.reject_ledger_mutation();

-- BR-213/215, api-guideline §5: key theo actor, 24 giờ, kết quả bất biến nằm trong sổ hoàn.
CREATE TABLE payment.refund_completion_idempotency (
    actor_account_code TEXT NOT NULL CHECK (actor_account_code COLLATE "C" ~ '^TK-[A-Z0-9]{6}$'),
    key_hash TEXT COLLATE "C" NOT NULL CHECK (key_hash ~ '^[0-9a-f]{64}$'),
    request_hash TEXT COLLATE "C" NOT NULL CHECK (request_hash ~ '^[0-9a-f]{64}$'),
    refund_due_id BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_payment_refund_completion_idempotency PRIMARY KEY (actor_account_code, key_hash),
    CONSTRAINT fk_payment_refund_completion_idempotency_result FOREIGN KEY (refund_due_id)
        REFERENCES payment.refund_completion (refund_due_id) DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT chk_payment_refund_completion_idempotency_time CHECK (
        isfinite(created_at) AND isfinite(expires_at) AND expires_at = created_at + interval '24 hours')
);
