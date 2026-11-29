-- database-guideline §2: dùng khoá số nội bộ. Giữ nguyên UUID công khai đã cấp ở V025.
ALTER TABLE payment.refund_destination_snapshot
    ADD COLUMN id BIGINT GENERATED ALWAYS AS IDENTITY;

ALTER TABLE payment.refund_destination_snapshot
    DROP CONSTRAINT refund_destination_snapshot_pkey,
    ADD CONSTRAINT pk_payment_refund_destination_snapshot PRIMARY KEY (id),
    ADD CONSTRAINT uq_payment_refund_destination_reference UNIQUE (reference);
