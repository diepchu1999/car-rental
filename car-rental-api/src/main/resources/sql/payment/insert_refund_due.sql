-- BR-215/239: ghi thêm; FK nguồn ép đúng receipt/đơn/chủ/chi nhánh/số tiền, UNIQUE chặn trùng nguồn.
INSERT INTO payment.refund_due (
    ledger_code_id, booking_code, customer_account_code, branch_code, amount, reason,
    source_receipt_id, source_receipt_amount, created_at, due_at, calendar_incomplete
)
SELECT c.id, :booking, :customer, :branch, :amount, :reason, r.id, :sourceAmount, :createdAt, :dueAt, :incomplete
FROM payment.ledger_code c
LEFT JOIN payment.ledger_code source ON source.code = :source
LEFT JOIN payment.receipt r ON r.ledger_code_id = source.id
WHERE c.code = :code AND c.entry_type = 'REFUND_DUE'
