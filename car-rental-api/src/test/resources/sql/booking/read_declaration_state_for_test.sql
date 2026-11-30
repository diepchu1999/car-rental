-- Đọc độc lập sau commit, chỉ metadata không chứa số tài khoản.
SELECT b.hold_expires_at AS booking_expiry, b.initial_hold_expires_at, b.deposit_declared_at,
       r.hold_expires_at AS reservation_expiry, r.hold_extended_at,
       b.status AS booking_status, r.status AS reservation_status,
       (SELECT count(*) FROM payment.receipt WHERE booking_code = b.code) AS receipts
FROM booking.booking b JOIN availability.reservation r ON r.code = b.reservation_code
WHERE b.code = :code;
