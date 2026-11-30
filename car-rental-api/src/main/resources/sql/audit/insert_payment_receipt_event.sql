-- BR-213/217: cùng transaction khoản thu, không bỏ qua audit trùng hoặc lỗi ghi.
INSERT INTO audit.audit_event
    (actor_account_code, action, subject_account_code, resource_code, occurred_at, request_id,
     booking_code, amount, actor_role, acting_for_role, override_reason)
VALUES (:actor, :action, :subject, :resource, :at, :requestId,
        :booking, :amount, :role, :actingFor, :reason);
