-- Đọc nguyên giá trị đã lưu, không tính lại lịch/hạn.
SELECT c.code, d.booking_code, d.customer_account_code, d.branch_code, d.amount, d.reason,
       source.code AS source_code, d.source_receipt_amount, d.created_at, d.due_at, d.calendar_incomplete
FROM payment.refund_due d JOIN payment.ledger_code c ON c.id = d.ledger_code_id
LEFT JOIN payment.receipt r ON r.id = d.source_receipt_id
LEFT JOIN payment.ledger_code source ON source.id = r.ledger_code_id
WHERE c.code = :code
