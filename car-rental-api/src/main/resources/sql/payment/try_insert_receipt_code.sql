-- Đụng mã ngẫu nhiên là retry kỹ thuật, không đưa PostgreSQL transaction vào trạng thái aborted.
INSERT INTO payment.ledger_code (code, entry_type) VALUES (:code, 'RECEIPT')
ON CONFLICT ON CONSTRAINT uq_payment_ledger_code DO NOTHING
RETURNING id
