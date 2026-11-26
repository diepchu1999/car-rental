-- BR-239: UNIQUE theo tài khoản công ty + mã giao dịch, không đọc trước để quyết định trùng.
INSERT INTO payment.receipt (
    ledger_code_id, booking_code, customer_account_code, branch_code,
    company_bank_code, company_account_number, bank_transaction_reference, amount,
    recorded_by_account_code, recorded_by_role, acting_for_role, override_reason, recorded_at
)
SELECT id, :booking, :customer, :branch, :bank, :account, :reference, :amount,
       :actor, :role, :actingFor, :reason, :at
FROM payment.ledger_code WHERE code = :code AND entry_type = 'RECEIPT'
