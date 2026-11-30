SELECT (SELECT count(*) FROM payment.refund_due WHERE booking_code = :booking) AS refunds,
       (SELECT count(*) FROM audit.audit_event WHERE booking_code = :booking) AS audits
