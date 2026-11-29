INSERT INTO payment.refund_completion_idempotency (
    actor_account_code, key_hash, request_hash, refund_due_id, created_at, expires_at
)
SELECT :actor, :keyHash, :requestHash, d.id, :at, :expiresAt
FROM payment.refund_due d JOIN payment.ledger_code c ON c.id = d.ledger_code_id
WHERE c.code = :refundCode
ON CONFLICT ON CONSTRAINT pk_payment_refund_completion_idempotency DO UPDATE
SET request_hash = EXCLUDED.request_hash, refund_due_id = EXCLUDED.refund_due_id,
    created_at = EXCLUDED.created_at, expires_at = EXCLUDED.expires_at
WHERE payment.refund_completion_idempotency.expires_at <= EXCLUDED.created_at
RETURNING request_hash
