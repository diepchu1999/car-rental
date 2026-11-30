-- Lưu phong bì mã hoá đã được dùng để trả thông tin chuyển khoản.
INSERT INTO payment.refund_destination_snapshot (
    reference, refund_due_id, destination_key_version, destination_nonce, destination_ciphertext,
    prepared_by_account_code, prepared_at
)
SELECT :reference, d.id, :keyVersion, :nonce, :ciphertext, :actor, :at
FROM payment.refund_due d JOIN payment.ledger_code c ON c.id = d.ledger_code_id
WHERE c.code = :refundCode
