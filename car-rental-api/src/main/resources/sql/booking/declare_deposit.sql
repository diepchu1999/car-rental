-- BR-238: dấu một lần và hạn thực tế từ availability; cùng transaction ngoài.
UPDATE booking.booking
SET deposit_declared_at = :declaredAt, hold_expires_at = :holdExpiresAt
WHERE code = :code AND customer_account_code = :customerAccountCode
  AND status = 'PENDING_PAYMENT' AND deposit_declared_at IS NULL
  AND created_at <= :declaredAt AND hold_expires_at > :declaredAt;
