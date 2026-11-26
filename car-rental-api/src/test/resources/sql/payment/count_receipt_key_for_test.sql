SELECT count(*) FROM payment.receipt_idempotency k
WHERE k.key_hash = :keyHash OR EXISTS (
    SELECT 1 FROM payment.receipt r JOIN payment.ledger_code c ON c.id = r.ledger_code_id
    WHERE c.code = k.receipt_code AND r.booking_code = :booking
)
