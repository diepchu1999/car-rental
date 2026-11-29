-- BR-215: chỉ khoản chưa hoàn, kể cả quá hạn hoặc lịch lễ thiếu.
SELECT c.code, d.booking_code, d.branch_code, d.amount, d.reason, d.created_at, d.due_at, d.calendar_incomplete
FROM payment.refund_due d
JOIN payment.ledger_code c ON c.id = d.ledger_code_id
WHERE NOT EXISTS (SELECT 1 FROM payment.refund_completion r WHERE r.refund_due_id = d.id)
  AND (CAST(:afterTime AS timestamptz) IS NULL
       OR (d.due_at, c.code COLLATE "C") >
          (CAST(:afterTime AS timestamptz), CAST(:afterCode AS text) COLLATE "C"))
ORDER BY d.due_at, c.code COLLATE "C"
LIMIT :fetchLimit
