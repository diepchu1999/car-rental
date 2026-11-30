-- BR-214, ADR-0008: một ngân hàng hiện tại cho mỗi khách; chỉ FK cùng schema.
-- Cả bankCode/accountNumber/accountHolder nằm trong ciphertext AES-256-GCM.
CREATE TABLE identity.bank_account (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    account_id BIGINT NOT NULL,
    key_version INTEGER NOT NULL,
    nonce TEXT NOT NULL,
    ciphertext TEXT NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_bank_account PRIMARY KEY (id),
    CONSTRAINT uq_bank_account_owner UNIQUE (account_id),
    CONSTRAINT fk_bank_account_owner FOREIGN KEY (account_id) REFERENCES identity.account(id),
    CONSTRAINT chk_bank_account_key_version CHECK (key_version > 0),
    -- Nonce 12 byte = 16 ký tự Base64, không padding. GCM tag 16 byte + payload có độ dài riêng.
    CONSTRAINT chk_bank_account_nonce CHECK (nonce COLLATE "C" ~ '^[A-Za-z0-9+/]{16}$'),
    CONSTRAINT chk_bank_account_ciphertext CHECK (
        length(ciphertext) BETWEEN 44 AND 8192
        AND length(ciphertext) % 4 = 0
        AND ciphertext COLLATE "C" ~ '^[A-Za-z0-9+/]+={0,2}$'
    ),
    CONSTRAINT chk_bank_account_updated_at CHECK (isfinite(updated_at))
);
