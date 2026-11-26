SELECT actor_account_code, subject_account_code, resource_code, action, occurred_at,
       request_id, booking_code, amount, actor_role, acting_for_role, override_reason
FROM audit.audit_event WHERE resource_code = :code;
