-- Chỉ đọc trong payment; trả domain cho service, không trả nguyên row ra REST.
SELECT c.code, r.booking_code, r.customer_account_code, r.branch_code,
       r.company_bank_code, r.company_account_number, r.bank_transaction_reference, r.amount,
       r.recorded_by_account_code, r.recorded_by_role, r.override_reason, r.recorded_at
FROM payment.receipt r JOIN payment.ledger_code c ON c.id = r.ledger_code_id
WHERE c.code = :code
