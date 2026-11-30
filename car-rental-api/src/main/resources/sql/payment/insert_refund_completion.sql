-- Chỉ chép snapshot thuộc đúng khoản hoàn; số tiền và mốc nguồn lấy từ sổ.
INSERT INTO payment.refund_completion (
    ledger_code_id, refund_due_id, amount, refund_due_created_at,
    destination_key_version, destination_nonce, destination_ciphertext,
    recorded_by_account_code, recorded_by_role, completed_at
)
SELECT entry.id, d.id, d.amount, d.created_at,
       s.destination_key_version, s.destination_nonce, s.destination_ciphertext,
       :actor, :role, :at
FROM payment.refund_due d JOIN payment.ledger_code due_code ON due_code.id = d.ledger_code_id
JOIN payment.refund_destination_snapshot s ON s.refund_due_id = d.id
JOIN payment.ledger_code entry ON entry.code = :code AND entry.entry_type = 'REFUND_COMPLETION'
WHERE due_code.code = :refundCode AND s.reference = :reference
