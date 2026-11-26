-- Chỉ chạy trong transaction thử bị rollback; không gỡ ràng buộc.
UPDATE booking.booking SET
    deposit_declared_at = CASE :attack WHEN 'clear' THEN NULL
        WHEN 'move' THEN deposit_declared_at + interval '1 minute'
        WHEN 'expired' THEN initial_hold_expires_at
        WHEN 'cancelled' THEN created_at
        ELSE deposit_declared_at END,
    hold_expires_at = CASE :attack WHEN 'clear' THEN initial_hold_expires_at
        WHEN 'move' THEN hold_expires_at + interval '1 minute'
        WHEN 'expired' THEN initial_hold_expires_at + interval '12 hours'
        WHEN 'cancelled' THEN created_at + interval '12 hours'
        WHEN 'expiry' THEN hold_expires_at + interval '1 minute'
        ELSE hold_expires_at END,
    initial_hold_expires_at = CASE :attack WHEN 'initial' THEN initial_hold_expires_at + interval '1 minute'
        ELSE initial_hold_expires_at END
WHERE code = :code;
