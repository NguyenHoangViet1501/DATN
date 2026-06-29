-- Lịch sử import: list job phân trang + lọc theo khoảng ngày, sort created_at DESC.
-- Index created_at để tránh full scan khi range + ORDER BY (§1.11 EXPLAIN PLAN).
ALTER TABLE price_import_jobs
    ADD INDEX idx_job_created_at (created_at);
