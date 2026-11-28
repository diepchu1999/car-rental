-- Namespace TT dùng chung, chỉ bỏ qua va chạm mã ngẫu nhiên.
INSERT INTO payment.ledger_code (code, entry_type) VALUES (:code, 'REFUND_DUE')
ON CONFLICT ON CONSTRAINT uq_payment_ledger_code DO NOTHING
RETURNING id
