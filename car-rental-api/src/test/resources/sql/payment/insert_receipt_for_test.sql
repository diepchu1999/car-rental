INSERT INTO payment.receipt (ledger_code_id, booking_code, customer_account_code, branch_code,
    company_bank_code, company_account_number, bank_transaction_reference, amount,
    recorded_by_account_code, recorded_by_role, acting_for_role, override_reason, recorded_at)
VALUES (:codeId, :booking, :customer, :branch, :bank, :account, :reference, CAST(:amount AS numeric),
    :actor, :role, :actingFor, :reason, CAST(:recordedAt AS timestamptz)) RETURNING id;
