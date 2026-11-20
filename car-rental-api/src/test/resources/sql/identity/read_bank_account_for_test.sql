SELECT b.* FROM identity.bank_account b
JOIN identity.account a ON a.id = b.account_id
WHERE a.code = :accountCode
