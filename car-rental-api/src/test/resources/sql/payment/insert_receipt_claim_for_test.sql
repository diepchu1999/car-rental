-- Phá hoại TTL/FK trong transaction của test; không có receipt cho mã này.
INSERT INTO payment.receipt_idempotency (actor_account_code, key_hash, request_hash, receipt_code, created_at, expires_at)
VALUES ('TK-ACTOR1', :hash, :hash, 'TT-2611-ORPHAN00', timestamptz '2026-11-26T03:00:00Z',
        timestamptz '2026-11-26T03:00:00Z' + CAST(:ttl AS interval))
