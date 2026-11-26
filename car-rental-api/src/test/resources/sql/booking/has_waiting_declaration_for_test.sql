-- Kiểm có transaction thật đang chờ khoá booking, không trả dữ liệu nghiệp vụ.
SELECT EXISTS (SELECT 1 FROM pg_stat_activity
WHERE datname = current_database() AND pid <> pg_backend_pid()
  AND cardinality(pg_blocking_pids(pid)) > 0 AND query LIKE '%booking.booking%');
