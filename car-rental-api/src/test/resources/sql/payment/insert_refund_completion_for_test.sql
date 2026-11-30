INSERT INTO payment.refund_completion (ledger_code_id, refund_due_id, amount, refund_due_created_at,
    destination_key_version, destination_nonce, destination_ciphertext,
    recorded_by_account_code, recorded_by_role, completed_at)
VALUES (:codeId, :dueId, CAST(:amount AS numeric), CAST(:createdAt AS timestamptz), :version, :nonce,
    :ciphertext, :actor, :role, CAST(:completedAt AS timestamptz)) RETURNING id;
