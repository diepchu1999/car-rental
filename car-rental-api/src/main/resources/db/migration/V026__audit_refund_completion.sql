-- BR-213/215: audit thao tác thu và hoàn tách loại, cùng các giới hạn dữ liệu hiện có.
ALTER TABLE audit.audit_event DROP CONSTRAINT chk_audit_action;
ALTER TABLE audit.audit_event ADD CONSTRAINT chk_audit_action CHECK (
    action IN ('DOCUMENT_VIEW_OPENED', 'PAYMENT_RECEIPT_RECORDED',
        'PAYMENT_RECEIPT_RECORDED_ON_BEHALF', 'PAYMENT_REFUND_COMPLETED')
);
ALTER TABLE audit.audit_event DROP CONSTRAINT chk_audit_resource;
ALTER TABLE audit.audit_event ADD CONSTRAINT chk_audit_resource CHECK (
    (action = 'DOCUMENT_VIEW_OPENED' AND resource_code COLLATE "C" ~ '^GT-[A-Z0-9]{6}$')
    OR (action IN ('PAYMENT_RECEIPT_RECORDED', 'PAYMENT_RECEIPT_RECORDED_ON_BEHALF', 'PAYMENT_REFUND_COMPLETED')
        AND resource_code COLLATE "C" ~ '^TT-[0-9]{2}(0[1-9]|1[0-2])-[A-Z0-9]{8}$')
);
ALTER TABLE audit.audit_event DROP CONSTRAINT chk_audit_payment_details;
ALTER TABLE audit.audit_event ADD CONSTRAINT chk_audit_payment_details CHECK (
    (action = 'DOCUMENT_VIEW_OPENED' AND booking_code IS NULL AND amount IS NULL
        AND actor_role IS NULL AND acting_for_role IS NULL AND override_reason IS NULL)
    OR (action IN ('PAYMENT_RECEIPT_RECORDED', 'PAYMENT_RECEIPT_RECORDED_ON_BEHALF', 'PAYMENT_REFUND_COMPLETED')
        AND booking_code IS NOT NULL AND booking_code COLLATE "C" ~ '^DT-[0-9]{2}(0[1-9]|1[0-2])-[A-Z0-9]{6}$'
        AND amount IS NOT NULL AND amount > 0 AND amount = trunc(amount)
        AND amount NOT IN ('NaN'::NUMERIC, 'Infinity'::NUMERIC, '-Infinity'::NUMERIC)
        AND actor_role IS NOT NULL
        AND ((action IN ('PAYMENT_RECEIPT_RECORDED', 'PAYMENT_REFUND_COMPLETED') AND actor_role IN ('ACCOUNTANT', 'ADMIN')
                AND acting_for_role IS NULL AND override_reason IS NULL)
            OR (action = 'PAYMENT_RECEIPT_RECORDED_ON_BEHALF' AND actor_role = 'BRANCH_MANAGER'
                AND acting_for_role IS NOT NULL AND acting_for_role = 'ACCOUNTANT'
                AND override_reason IS NOT NULL AND length(override_reason) BETWEEN 1 AND 1024
                AND length(btrim(override_reason)) > 0 AND override_reason !~ '[[:cntrl:]]')))
);
CREATE UNIQUE INDEX uq_audit_payment_refund_completion ON audit.audit_event (resource_code)
    WHERE action = 'PAYMENT_REFUND_COMPLETED';
