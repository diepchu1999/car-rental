-- BR-104/239: chỉ bên thắng chuyển đơn và ghi một sự kiện trong transaction của khoản thu.
WITH confirmed AS (
    UPDATE booking.booking
    SET status = 'CONFIRMED', status_changed_at = :changedAt
    WHERE code = :code AND status = 'PENDING_PAYMENT'
      AND hold_expires_at = :holdExpiresAt AND hold_expires_at > :changedAt
      AND status_changed_at <= :changedAt AND company_bank_code IS NOT NULL
    RETURNING id, status_changed_at
)
INSERT INTO booking.status_history (booking_id, from_status, to_status, actor_account_code, reason, occurred_at)
SELECT id, 'PENDING_PAYMENT', 'CONFIRMED', :actorAccountCode, 'DEPOSIT_PAID', status_changed_at
FROM confirmed;
