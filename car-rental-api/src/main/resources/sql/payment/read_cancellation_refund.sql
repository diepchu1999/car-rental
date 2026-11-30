-- Khách huỷ và job chỉ được tạo chung một nghĩa vụ tổng của lần huỷ đơn.
SELECT c.code, d.booking_code, d.customer_account_code, d.branch_code, d.amount, d.reason,
       NULL::text AS source_code, d.source_receipt_amount, d.created_at, d.due_at, d.calendar_incomplete
FROM payment.refund_due d JOIN payment.ledger_code c ON c.id = d.ledger_code_id
WHERE d.booking_code = :booking AND d.source_receipt_id IS NULL
