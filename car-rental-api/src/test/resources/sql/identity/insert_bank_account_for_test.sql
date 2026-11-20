INSERT INTO identity.bank_account (account_id, key_version, nonce, ciphertext, updated_at)
VALUES (:owner, :version, :nonce, :ciphertext, CAST(:updatedAt AS timestamptz))
