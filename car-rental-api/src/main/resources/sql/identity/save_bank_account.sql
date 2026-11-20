-- BR-214: không đọc trước khi ghi; UNIQUE(account_id) phân xử hai lượt đăng ký đầu tiên.
INSERT INTO identity.bank_account (account_id, key_version, nonce, ciphertext, updated_at)
SELECT id, :version, :nonce, :ciphertext, :updatedAt
FROM identity.account WHERE code = :accountCode
ON CONFLICT (account_id) DO UPDATE SET
    key_version = EXCLUDED.key_version, nonce = EXCLUDED.nonce,
    ciphertext = EXCLUDED.ciphertext, updated_at = EXCLUDED.updated_at
