SELECT (SELECT count(*) FROM payment.receipt WHERE booking_code = :booking) AS receipts,
       (SELECT count(*) FROM audit.audit_event WHERE booking_code = :booking) AS audits
