-- BR-238, ADR-0014: hạn ban đầu dùng phát lại kết quả tạo; hạn hiện tại dùng cho job.
-- Flyway chạy migration trong một transaction; DDL giữ khoá bảng tới commit.
ALTER TABLE booking.booking ADD COLUMN initial_hold_expires_at TIMESTAMPTZ;
ALTER TABLE booking.booking ADD COLUMN deposit_declared_at TIMESTAMPTZ;
DROP TRIGGER trg_booking_snapshot_immutable ON booking.booking;
UPDATE booking.booking SET initial_hold_expires_at = hold_expires_at;
ALTER TABLE booking.booking ALTER COLUMN initial_hold_expires_at SET NOT NULL;
ALTER TABLE booking.booking ADD CONSTRAINT chk_booking_deposit_declaration CHECK (
    (deposit_declared_at IS NULL AND hold_expires_at = initial_hold_expires_at)
      OR (deposit_declared_at IS NOT NULL AND isfinite(deposit_declared_at)
          AND isfinite(initial_hold_expires_at) AND initial_hold_expires_at > created_at
          AND company_bank_code IS NOT NULL AND declared_hold_duration_seconds IS NOT NULL
          AND deposit_declared_at >= created_at AND deposit_declared_at < initial_hold_expires_at
          AND hold_expires_at > deposit_declared_at
          AND hold_expires_at = deposit_declared_at
              + (trunc(declared_hold_duration_seconds * 1000000)::text || ' microseconds')::interval)
);

CREATE OR REPLACE FUNCTION booking.protect_snapshot() RETURNS TRIGGER LANGUAGE plpgsql AS $function$
BEGIN
    IF (to_jsonb(NEW) - ARRAY['status', 'status_changed_at', 'hold_expires_at', 'deposit_declared_at'])
        IS DISTINCT FROM
       (to_jsonb(OLD) - ARRAY['status', 'status_changed_at', 'hold_expires_at', 'deposit_declared_at']) THEN
        RAISE EXCEPTION 'Booking snapshot is immutable.'
            USING ERRCODE = '23514', SCHEMA = TG_TABLE_SCHEMA, TABLE = TG_TABLE_NAME, CONSTRAINT = 'chk_booking_snapshot_immutable';
    END IF;
    IF OLD.deposit_declared_at IS NOT NULL THEN
        IF NEW.deposit_declared_at IS DISTINCT FROM OLD.deposit_declared_at
            OR NEW.hold_expires_at IS DISTINCT FROM OLD.hold_expires_at THEN
            RAISE EXCEPTION 'Deposit declaration is immutable.'
                USING ERRCODE = '23514', SCHEMA = TG_TABLE_SCHEMA, TABLE = TG_TABLE_NAME, CONSTRAINT = 'chk_booking_deposit_declaration_once';
        END IF;
    ELSIF NEW.deposit_declared_at IS NOT NULL THEN
        IF OLD.status <> 'PENDING_PAYMENT' OR NEW.status <> OLD.status
            OR NEW.status_changed_at <> OLD.status_changed_at THEN
            RAISE EXCEPTION 'Only pending bookings accept a deposit declaration.'
                USING ERRCODE = '23514', SCHEMA = TG_TABLE_SCHEMA, TABLE = TG_TABLE_NAME, CONSTRAINT = 'chk_booking_deposit_declaration_once';
        END IF;
    ELSIF NEW.hold_expires_at IS DISTINCT FROM OLD.hold_expires_at THEN
        RAISE EXCEPTION 'Booking snapshot is immutable.'
            USING ERRCODE = '23514', SCHEMA = TG_TABLE_SCHEMA, TABLE = TG_TABLE_NAME, CONSTRAINT = 'chk_booking_snapshot_immutable';
    END IF;
    RETURN NEW;
END;
$function$;
CREATE TRIGGER trg_booking_snapshot_immutable BEFORE UPDATE ON booking.booking
    FOR EACH ROW EXECUTE FUNCTION booking.protect_snapshot();

-- Hạn ban đầu lấy đúng từ lần INSERT, không đoán hoặc đọc cấu hình cho đơn cũ.
CREATE FUNCTION booking.initialize_deposit_declaration() RETURNS TRIGGER LANGUAGE plpgsql AS $function$
BEGIN
    IF NEW.deposit_declared_at IS NOT NULL
        OR (NEW.initial_hold_expires_at IS NOT NULL AND NEW.initial_hold_expires_at <> NEW.hold_expires_at) THEN
        RAISE EXCEPTION 'Deposit declaration must follow booking creation.'
            USING ERRCODE = '23514', SCHEMA = TG_TABLE_SCHEMA, TABLE = TG_TABLE_NAME, CONSTRAINT = 'chk_booking_deposit_declaration_once';
    END IF;
    NEW.initial_hold_expires_at := NEW.hold_expires_at;
    RETURN NEW;
END;
$function$;
CREATE TRIGGER trg_booking_initialize_declaration BEFORE INSERT ON booking.booking
    FOR EACH ROW EXECUTE FUNCTION booking.initialize_deposit_declaration();
