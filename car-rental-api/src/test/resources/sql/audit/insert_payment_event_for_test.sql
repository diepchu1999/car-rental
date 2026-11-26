-- Fixture phá hoại trực tiếp, luôn bọc SensitiveSql và transaction.
INSERT INTO audit.audit_event
    (actor_account_code, action, subject_account_code, resource_code, occurred_at, request_id,
     booking_code, amount, actor_role, acting_for_role, override_reason)
VALUES (:actor, :action, :subject, :resource, CAST(:at AS timestamptz), :requestId,
        :booking, CAST(:amount AS numeric), :role, :actingFor, :reason);
