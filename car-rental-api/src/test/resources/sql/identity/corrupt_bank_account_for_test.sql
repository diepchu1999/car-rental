-- Chỉ fixture Testcontainers: phong bì đúng cấu trúc nhưng tag sai để kiểm lỗi 500 kín.
UPDATE identity.bank_account SET ciphertext = repeat('A', 44)
WHERE account_id = (SELECT id FROM identity.account WHERE code = :accountCode)
