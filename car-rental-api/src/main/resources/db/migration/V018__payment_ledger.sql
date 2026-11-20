-- BR-213/215/217/239, ADR-0011: tiền đã ghi không sửa/xoá; hoàn là bản ghi mới.
-- Chỉ FK trong payment. Đơn, khách, chi nhánh và người thao tác là tham chiếu logic (ADR-0008).
CREATE SCHEMA payment;

-- Namespace mã TT dùng chung cả ba loại, tránh hai tài nguyên có cùng mã công khai.
CREATE TABLE payment.ledger_code (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code TEXT NOT NULL,
    entry_type TEXT NOT NULL,
    CONSTRAINT uq_payment_ledger_code UNIQUE (code),
    CONSTRAINT uq_payment_ledger_code_type UNIQUE (id, entry_type),
    CONSTRAINT chk_payment_ledger_code CHECK (code COLLATE "C" ~ '^TT-[0-9]{2}(0[1-9]|1[0-2])-[A-Z0-9]{8}$'),
    CONSTRAINT chk_payment_ledger_type CHECK (entry_type IN ('RECEIPT', 'REFUND_DUE', 'REFUND_COMPLETION'))
);

CREATE TABLE payment.receipt (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ledger_code_id BIGINT NOT NULL,
    entry_type TEXT GENERATED ALWAYS AS ('RECEIPT'::text) STORED,
    booking_code TEXT NOT NULL,
    customer_account_code TEXT NOT NULL,
    branch_code TEXT NOT NULL,
    company_bank_code TEXT COLLATE "C" NOT NULL,
    company_account_number TEXT COLLATE "C" NOT NULL,
    bank_transaction_reference TEXT COLLATE "C" NOT NULL,
    -- NUMERIC không scale cố định: CHECK từ chối số lẻ, không tự làm tròn tiền thực nhận.
    amount NUMERIC NOT NULL,
    recorded_by_account_code TEXT NOT NULL,
    recorded_by_role TEXT NOT NULL,
    acting_for_role TEXT,
    override_reason TEXT,
    recorded_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_payment_receipt_code UNIQUE (ledger_code_id),
    CONSTRAINT fk_payment_receipt_code FOREIGN KEY (ledger_code_id, entry_type)
        REFERENCES payment.ledger_code (id, entry_type),
    -- BR-239: vĩnh viễn chặn cùng giao dịch, kể cả actor/key khác và key 24 giờ đã hết hạn.
    CONSTRAINT uq_payment_receipt_bank_transaction UNIQUE (company_bank_code, company_account_number, bank_transaction_reference),
    CONSTRAINT uq_payment_receipt_source UNIQUE (id, booking_code, customer_account_code, branch_code, amount),
    CONSTRAINT chk_payment_receipt_booking CHECK (booking_code COLLATE "C" ~ '^DT-[0-9]{2}(0[1-9]|1[0-2])-[A-Z0-9]{6}$'),
    CONSTRAINT chk_payment_receipt_customer CHECK (customer_account_code COLLATE "C" ~ '^TK-[A-Z0-9]{6}$'),
    CONSTRAINT chk_payment_receipt_branch CHECK (branch_code COLLATE "C" ~ '^CN-[A-Z0-9]{6}$'),
    -- Giới hạn kỹ thuật để index ba cột không vượt giới hạn B-tree; không suy định dạng từng ngân hàng.
    CONSTRAINT chk_payment_receipt_bank CHECK (
        length(company_bank_code) BETWEEN 1 AND 64 AND company_bank_code = btrim(company_bank_code)
        AND company_bank_code !~ '[[:cntrl:]]'
        AND length(company_account_number) BETWEEN 1 AND 128 AND company_account_number = btrim(company_account_number)
        AND company_account_number !~ '[[:cntrl:]]'
    ),
    CONSTRAINT chk_payment_receipt_reference CHECK (
        length(bank_transaction_reference) BETWEEN 1 AND 256
        AND bank_transaction_reference = btrim(bank_transaction_reference)
        AND bank_transaction_reference !~ '[[:cntrl:]]'
    ),
    CONSTRAINT chk_payment_receipt_amount CHECK (
        amount > 0 AND amount = trunc(amount) AND amount NOT IN ('NaN'::numeric, 'Infinity'::numeric, '-Infinity'::numeric)
    ),
    CONSTRAINT chk_payment_receipt_actor CHECK (recorded_by_account_code COLLATE "C" ~ '^TK-[A-Z0-9]{6}$'),
    -- BR-217: ghi thay cho VAI ACCOUNTANT; tuyệt đối không thêm mã kế toán được ghi thay.
    CONSTRAINT chk_payment_receipt_override CHECK (
        (recorded_by_role IN ('ACCOUNTANT', 'ADMIN') AND acting_for_role IS NULL AND override_reason IS NULL)
        OR (recorded_by_role = 'BRANCH_MANAGER' AND acting_for_role IS NOT NULL AND acting_for_role = 'ACCOUNTANT'
            AND override_reason IS NOT NULL AND length(btrim(override_reason)) BETWEEN 1 AND 1024
            AND override_reason !~ '[[:cntrl:]]')
    ),
    CONSTRAINT chk_payment_receipt_time CHECK (isfinite(recorded_at))
);
CREATE INDEX idx_payment_receipt_booking ON payment.receipt (booking_code, recorded_at, id);

CREATE TABLE payment.refund_due (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ledger_code_id BIGINT NOT NULL,
    entry_type TEXT GENERATED ALWAYS AS ('REFUND_DUE'::text) STORED,
    booking_code TEXT NOT NULL,
    customer_account_code TEXT NOT NULL,
    branch_code TEXT NOT NULL,
    amount NUMERIC NOT NULL,
    reason TEXT NOT NULL,
    source_receipt_id BIGINT,
    source_receipt_amount NUMERIC,
    created_at TIMESTAMPTZ NOT NULL,
    due_at TIMESTAMPTZ NOT NULL,
    calendar_incomplete BOOLEAN NOT NULL,
    CONSTRAINT uq_payment_refund_due_code UNIQUE (ledger_code_id),
    CONSTRAINT fk_payment_refund_due_code FOREIGN KEY (ledger_code_id, entry_type)
        REFERENCES payment.ledger_code (id, entry_type),
    -- Một khoản thu chỉ sinh tối đa một khoản phải hoàn của chính nó.
    CONSTRAINT uq_payment_refund_due_receipt UNIQUE (source_receipt_id),
    CONSTRAINT fk_payment_refund_due_receipt FOREIGN KEY
        (source_receipt_id, booking_code, customer_account_code, branch_code, source_receipt_amount)
        REFERENCES payment.receipt (id, booking_code, customer_account_code, branch_code, amount),
    CONSTRAINT uq_payment_refund_due_completion_source UNIQUE (id, amount, created_at),
    CONSTRAINT chk_payment_refund_due_booking CHECK (booking_code COLLATE "C" ~ '^DT-[0-9]{2}(0[1-9]|1[0-2])-[A-Z0-9]{6}$'),
    CONSTRAINT chk_payment_refund_due_customer CHECK (customer_account_code COLLATE "C" ~ '^TK-[A-Z0-9]{6}$'),
    CONSTRAINT chk_payment_refund_due_branch CHECK (branch_code COLLATE "C" ~ '^CN-[A-Z0-9]{6}$'),
    CONSTRAINT chk_payment_refund_due_amount CHECK (
        amount > 0 AND amount = trunc(amount) AND amount NOT IN ('NaN'::numeric, 'Infinity'::numeric, '-Infinity'::numeric)
    ),
    CONSTRAINT chk_payment_refund_due_source CHECK (
        (reason IN ('EXCESS_RECEIPT', 'CANCELLED_BOOKING_RECEIPT')
            AND source_receipt_id IS NOT NULL AND source_receipt_amount IS NOT NULL
            AND amount <= source_receipt_amount)
        OR (reason IN ('CUSTOMER_CANCELLATION', 'HOLD_EXPIRY')
            AND source_receipt_id IS NULL AND source_receipt_amount IS NULL)
    ),
    -- BR-215: hạn đã tính được lưu nguyên vẹn; calendar_incomplete không chặn ghi khoản phải hoàn.
    CONSTRAINT chk_payment_refund_due_time CHECK (
        isfinite(created_at) AND isfinite(due_at) AND due_at > created_at
        AND (due_at AT TIME ZONE 'Asia/Ho_Chi_Minh')::time = time '23:59:59.999999'
    )
);
-- Huỷ bởi khách và job là hai đường tới cùng một lần huỷ, không được sinh hai khoản tổng.
CREATE UNIQUE INDEX uq_payment_refund_due_cancellation ON payment.refund_due (booking_code)
    WHERE source_receipt_id IS NULL;
CREATE INDEX idx_payment_refund_due_deadline ON payment.refund_due (due_at, id);
CREATE INDEX idx_payment_refund_due_booking ON payment.refund_due (booking_code, id);

CREATE TABLE payment.refund_completion (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ledger_code_id BIGINT NOT NULL,
    entry_type TEXT GENERATED ALWAYS AS ('REFUND_COMPLETION'::text) STORED,
    refund_due_id BIGINT NOT NULL,
    amount NUMERIC NOT NULL,
    refund_due_created_at TIMESTAMPTZ NOT NULL,
    -- BR-215: bản sao tài khoản đích thực tế; không đọc ngân hàng hiện tại để dựng lại lịch sử.
    destination_key_version INTEGER NOT NULL,
    destination_nonce TEXT NOT NULL,
    destination_ciphertext TEXT NOT NULL,
    recorded_by_account_code TEXT NOT NULL,
    recorded_by_role TEXT NOT NULL,
    completed_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_payment_refund_completion_code UNIQUE (ledger_code_id),
    CONSTRAINT fk_payment_refund_completion_code FOREIGN KEY (ledger_code_id, entry_type)
        REFERENCES payment.ledger_code (id, entry_type),
    CONSTRAINT uq_payment_refund_completion_due UNIQUE (refund_due_id),
    -- CSDL ép số hoàn bằng đúng khoản phải hoàn, không tin amount do phía gọi tự khai.
    CONSTRAINT fk_payment_refund_completion_due FOREIGN KEY (refund_due_id, amount, refund_due_created_at)
        REFERENCES payment.refund_due (id, amount, created_at),
    CONSTRAINT chk_payment_refund_completion_amount CHECK (
        amount > 0 AND amount = trunc(amount) AND amount NOT IN ('NaN'::numeric, 'Infinity'::numeric, '-Infinity'::numeric)
    ),
    CONSTRAINT chk_payment_refund_completion_destination CHECK (
        destination_key_version > 0
        AND destination_nonce COLLATE "C" ~ '^[A-Za-z0-9+/]{16}$'
        AND length(destination_ciphertext) BETWEEN 44 AND 8192
        AND length(destination_ciphertext) % 4 = 0
        AND destination_ciphertext COLLATE "C" ~ '^[A-Za-z0-9+/]+={0,2}$'
    ),
    CONSTRAINT chk_payment_refund_completion_actor CHECK (
        recorded_by_account_code COLLATE "C" ~ '^TK-[A-Z0-9]{6}$'
        AND recorded_by_role IN ('ACCOUNTANT', 'ADMIN')
    ),
    CONSTRAINT chk_payment_refund_completion_time CHECK (isfinite(completed_at) AND completed_at >= refund_due_created_at)
);

CREATE FUNCTION payment.reject_ledger_mutation() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION USING ERRCODE = '23514', MESSAGE = 'Payment ledger entries are append-only.',
        SCHEMA = TG_TABLE_SCHEMA, TABLE = TG_TABLE_NAME, CONSTRAINT = 'chk_payment_ledger_append_only';
END;
$$;
-- Chặn cả lệnh tác động 0 hàng và TRUNCATE; không chỉ kiểm ở application hoặc dựa vào convention.
CREATE TRIGGER trg_payment_code_append_only BEFORE UPDATE OR DELETE OR TRUNCATE ON payment.ledger_code
    FOR EACH STATEMENT EXECUTE FUNCTION payment.reject_ledger_mutation();
CREATE TRIGGER trg_payment_receipt_append_only BEFORE UPDATE OR DELETE OR TRUNCATE ON payment.receipt
    FOR EACH STATEMENT EXECUTE FUNCTION payment.reject_ledger_mutation();
CREATE TRIGGER trg_payment_refund_due_append_only BEFORE UPDATE OR DELETE OR TRUNCATE ON payment.refund_due
    FOR EACH STATEMENT EXECUTE FUNCTION payment.reject_ledger_mutation();
CREATE TRIGGER trg_payment_refund_completion_append_only BEFORE UPDATE OR DELETE OR TRUNCATE ON payment.refund_completion
    FOR EACH STATEMENT EXECUTE FUNCTION payment.reject_ledger_mutation();

-- Mã và dòng tiền có thể chèn bằng hai câu SQL, nhưng không thể commit mã chưa có đúng loại dòng.
CREATE FUNCTION payment.require_ledger_entry() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE present BOOLEAN;
BEGIN
    CASE NEW.entry_type
        WHEN 'RECEIPT' THEN SELECT EXISTS(SELECT 1 FROM payment.receipt WHERE ledger_code_id = NEW.id) INTO present;
        WHEN 'REFUND_DUE' THEN SELECT EXISTS(SELECT 1 FROM payment.refund_due WHERE ledger_code_id = NEW.id) INTO present;
        WHEN 'REFUND_COMPLETION' THEN SELECT EXISTS(SELECT 1 FROM payment.refund_completion WHERE ledger_code_id = NEW.id) INTO present;
    END CASE;
    IF NOT present THEN
        RAISE EXCEPTION USING ERRCODE = '23514', MESSAGE = 'Payment code requires a matching ledger entry.',
            SCHEMA = 'payment', TABLE = 'ledger_code', CONSTRAINT = 'chk_payment_code_has_entry';
    END IF;
    RETURN NULL;
END;
$$;
CREATE CONSTRAINT TRIGGER trg_payment_code_has_entry AFTER INSERT ON payment.ledger_code
    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION payment.require_ledger_entry();
