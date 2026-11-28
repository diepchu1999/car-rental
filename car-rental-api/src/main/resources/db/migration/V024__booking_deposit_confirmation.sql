-- BR-104/239: xác nhận chỉ hợp lệ với snapshot thanh toán có thật và mốc trong hạn.
ALTER TABLE booking.booking DROP CONSTRAINT chk_booking_status;
ALTER TABLE booking.booking ADD CONSTRAINT chk_booking_status
    CHECK (status IN ('PENDING_PAYMENT', 'CONFIRMED', 'CANCELLED'));
ALTER TABLE booking.booking ADD CONSTRAINT chk_booking_confirmation CHECK (
    status <> 'CONFIRMED' OR (company_bank_code IS NOT NULL AND status_changed_at < hold_expires_at
        AND (deposit_declared_at IS NULL OR status_changed_at >= deposit_declared_at))
);

ALTER TABLE booking.status_history DROP CONSTRAINT chk_booking_history_transition;
ALTER TABLE booking.status_history ADD CONSTRAINT chk_booking_history_transition CHECK (
    (from_status IS NULL AND to_status = 'PENDING_PAYMENT' AND reason = 'CREATED' AND actor_account_code IS NOT NULL)
    OR (from_status = 'PENDING_PAYMENT' AND from_status IS NOT NULL AND (
        (to_status = 'CANCELLED' AND ((reason = 'CUSTOMER_CANCELLED' AND actor_account_code IS NOT NULL)
            OR (reason = 'HOLD_EXPIRED' AND actor_account_code IS NULL)))
        OR (to_status = 'CONFIRMED' AND reason = 'DEPOSIT_PAID' AND actor_account_code IS NOT NULL)
    ))
);
