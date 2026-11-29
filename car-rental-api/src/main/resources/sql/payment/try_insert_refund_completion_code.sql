INSERT INTO payment.ledger_code (code, entry_type)
VALUES (:code, 'REFUND_COMPLETION')
ON CONFLICT ON CONSTRAINT uq_payment_ledger_code DO NOTHING
RETURNING id
