-- BR-238: không thay hạn cũ, không tạo sự kiện báo chuyển giả cho dữ liệu đã có.
ALTER TABLE availability.reservation ADD COLUMN hold_extended_at TIMESTAMPTZ;
ALTER TABLE availability.reservation ADD CONSTRAINT chk_reservation_hold_extension CHECK (
    hold_extended_at IS NULL OR
    (kind = 'RENTAL' AND hold_expires_at IS NOT NULL
     AND hold_extended_at >= created_at AND hold_expires_at > hold_extended_at)
);

-- Cấm xoá/sửa dấu một lần; giữ nguyên hạn mới khi confirm/release/expire.
CREATE FUNCTION availability.protect_hold_extension() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'INSERT' THEN
        IF NEW.hold_extended_at IS NOT NULL THEN
            RAISE EXCEPTION 'Hold extension must follow an existing hold.'
                USING ERRCODE = '23514', CONSTRAINT = 'chk_reservation_hold_extension_once';
        END IF;
    ELSIF OLD.hold_extended_at IS NOT NULL THEN
        IF NEW.hold_extended_at IS DISTINCT FROM OLD.hold_extended_at
            OR NEW.hold_expires_at IS DISTINCT FROM OLD.hold_expires_at THEN
            RAISE EXCEPTION 'Hold extension is immutable.'
                USING ERRCODE = '23514', CONSTRAINT = 'chk_reservation_hold_extension_once';
        END IF;
    ELSIF NEW.hold_extended_at IS NOT NULL THEN
        IF OLD.kind <> 'RENTAL' OR OLD.status <> 'HELD' OR NEW.status <> OLD.status
            OR NEW.hold_extended_at < OLD.created_at
            OR OLD.hold_expires_at IS NULL OR NEW.hold_extended_at >= OLD.hold_expires_at THEN
            RAISE EXCEPTION 'Only an unexpired held rental can be extended.'
                USING ERRCODE = '23514', CONSTRAINT = 'chk_reservation_hold_extension_once';
        END IF;
    ELSIF NEW.hold_expires_at IS DISTINCT FROM OLD.hold_expires_at THEN
        RAISE EXCEPTION 'Changing the hold expiry requires its declaration.'
            USING ERRCODE = '23514', CONSTRAINT = 'chk_reservation_hold_extension_once';
    END IF;
    RETURN NEW;
END;
$$;
CREATE TRIGGER trg_reservation_hold_extension_once
    BEFORE INSERT OR UPDATE ON availability.reservation
    FOR EACH ROW EXECUTE FUNCTION availability.protect_hold_extension();
