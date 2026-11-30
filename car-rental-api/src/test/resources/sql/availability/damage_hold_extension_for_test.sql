-- Phá hoại trong transaction riêng luôn rollback khi constraint từ chối.
UPDATE availability.reservation SET hold_extended_at = CAST(:declaredAt AS timestamptz),
    hold_expires_at = CAST(:deadline AS timestamptz) WHERE code = :code;
