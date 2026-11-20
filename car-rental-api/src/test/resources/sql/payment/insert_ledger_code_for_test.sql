INSERT INTO payment.ledger_code (code, entry_type) VALUES (:code, :type) RETURNING id;
