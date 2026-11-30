SELECT b.status AS booking_status, r.status AS reservation_status,
       b.status_changed_at, r.status_changed_at AS reservation_changed_at,
       (SELECT count(*) FROM booking.status_history
           WHERE booking_id = b.id AND reason = 'DEPOSIT_PAID') AS confirmations,
       (SELECT count(*) FROM payment.receipt WHERE booking_code = b.code) AS receipts,
       (SELECT count(*) FROM audit.audit_event
           WHERE booking_code = b.code AND action IN ('PAYMENT_RECEIPT_RECORDED', 'PAYMENT_RECEIPT_RECORDED_ON_BEHALF')) AS audits,
       (SELECT COALESCE(sum(amount), 0) FROM payment.refund_due WHERE booking_code = b.code) AS amount_due
FROM booking.booking b JOIN availability.reservation r ON r.code = b.reservation_code
WHERE b.code = :code;
