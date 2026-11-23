-- ADR-0014, BR-238/240: không backfill tài khoản/thời lượng giả cho đơn cũ.
ALTER TABLE booking.booking
    ADD COLUMN company_bank_code TEXT,
    ADD COLUMN company_account_number TEXT,
    ADD COLUMN company_account_holder TEXT,
    ADD COLUMN declared_hold_duration_seconds NUMERIC;

ALTER TABLE booking.booking ADD CONSTRAINT chk_booking_payment_terms CHECK (
    (company_bank_code IS NULL AND company_account_number IS NULL AND company_account_holder IS NULL
        AND declared_hold_duration_seconds IS NULL)
    OR
    (company_bank_code IS NOT NULL AND company_account_number IS NOT NULL AND company_account_holder IS NOT NULL
        AND declared_hold_duration_seconds IS NOT NULL
        AND length(company_bank_code) BETWEEN 1 AND 64 AND company_bank_code = btrim(company_bank_code)
        AND company_bank_code !~ '[[:cntrl:]]'
        AND length(company_account_number) BETWEEN 1 AND 128 AND company_account_number = btrim(company_account_number)
        AND company_account_number !~ '[[:cntrl:]]'
        AND length(company_account_holder) BETWEEN 1 AND 256 AND company_account_holder = btrim(company_account_holder)
        AND company_account_holder !~ '[[:cntrl:]]'
        AND declared_hold_duration_seconds > 0
        AND declared_hold_duration_seconds NOT IN ('NaN'::numeric, 'Infinity'::numeric, '-Infinity'::numeric)
        AND declared_hold_duration_seconds * 1000000000 = trunc(declared_hold_duration_seconds * 1000000000))
);
-- protect_snapshot ở V016 so toàn bộ JSON trừ status/status_changed_at: tự bảo vệ cả bốn cột mới.
