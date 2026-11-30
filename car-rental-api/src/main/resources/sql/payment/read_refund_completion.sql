SELECT completed_code.code, due_code.code AS refund_code, r.amount, r.completed_at
FROM payment.refund_completion r
JOIN payment.ledger_code completed_code ON completed_code.id = r.ledger_code_id
JOIN payment.refund_due d ON d.id = r.refund_due_id
JOIN payment.ledger_code due_code ON due_code.id = d.ledger_code_id
WHERE due_code.code = :refundCode
