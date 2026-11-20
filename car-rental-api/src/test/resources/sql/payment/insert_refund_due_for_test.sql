INSERT INTO payment.refund_due (ledger_code_id, booking_code, customer_account_code, branch_code,
    amount, reason, source_receipt_id, source_receipt_amount, created_at, due_at, calendar_incomplete)
VALUES (:codeId, :booking, :customer, :branch, CAST(:amount AS numeric), :reason, :sourceId,
    CAST(:sourceAmount AS numeric), CAST(:createdAt AS timestamptz), CAST(:dueAt AS timestamptz), :incomplete) RETURNING id;
