-- BR-214: không đọc bản rõ, phong bì mã hoá hay thông tin tài khoản ngân hàng.
SELECT EXISTS (SELECT 1 FROM identity.bank_account b
JOIN identity.account a ON a.id = b.account_id WHERE a.code = :accountCode);
