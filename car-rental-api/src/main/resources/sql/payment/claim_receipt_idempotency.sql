-- Claim nguyên tử. Key hết hạn đúng 24 giờ được tái sử dụng, không gia hạn key còn hiệu lực.
INSERT INTO payment.receipt_idempotency (actor_account_code, key_hash, request_hash, receipt_code, created_at, expires_at)
VALUES (:actor, :keyHash, :requestHash, :code, :createdAt, :expiresAt)
ON CONFLICT ON CONSTRAINT pk_payment_receipt_idempotency DO UPDATE
SET request_hash = EXCLUDED.request_hash, receipt_code = EXCLUDED.receipt_code,
    created_at = EXCLUDED.created_at, expires_at = EXCLUDED.expires_at
WHERE payment.receipt_idempotency.expires_at <= EXCLUDED.created_at
RETURNING actor_account_code, key_hash, request_hash, receipt_code, created_at, expires_at
