-- Snapshot READ COMMITTED mới sau khi claim đã chờ request trước.
SELECT request_hash
FROM payment.refund_completion_idempotency
WHERE actor_account_code = :actor AND key_hash = :keyHash
FOR UPDATE
