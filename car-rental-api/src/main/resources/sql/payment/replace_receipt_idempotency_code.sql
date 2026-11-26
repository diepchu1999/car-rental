-- Chỉ sửa claim đang sở hữu sau va chạm mã; không sửa receipt hoặc cửa sổ 24 giờ.
UPDATE payment.receipt_idempotency SET receipt_code = :replacement
WHERE actor_account_code = :actor AND key_hash = :keyHash AND request_hash = :requestHash
  AND receipt_code = :code AND created_at = :createdAt AND expires_at = :expiresAt
