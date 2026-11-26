-- Snapshot READ COMMITTED mới sau khi INSERT đã chờ request cùng key commit.
SELECT actor_account_code, key_hash, request_hash, receipt_code, created_at, expires_at
FROM payment.receipt_idempotency
WHERE actor_account_code = :actor AND key_hash = :keyHash
FOR UPDATE
