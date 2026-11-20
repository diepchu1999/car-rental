-- BR-214: truy vấn duy nhất theo chủ đã xác thực; mọi giá trị được che trong log.
SELECT b.key_version, b.nonce, b.ciphertext
FROM identity.bank_account b
JOIN identity.account a ON a.id = b.account_id
WHERE a.code = :accountCode
