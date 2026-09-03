-- Đối soát giá vốn tự tính: đánh dấu ĐÃ HOÀN THÀNH / CHƯA HOÀN THÀNH như luồng "Import report".
-- Danh sách tách 2 tab theo cột này; đối soát đã hoàn thành coi như chốt sổ (chỉ xem, đưa lại được).
ALTER TABLE supplier_cost_import_jobs
    ADD COLUMN completed    BIT(1)      NOT NULL DEFAULT b'0' COMMENT 'đã hoàn thành đối soát',
    ADD COLUMN completed_at DATETIME(6) NULL COMMENT 'mốc đánh dấu hoàn thành; NULL khi đưa lại';

CREATE INDEX idx_sup_cost_job_completed ON supplier_cost_import_jobs (completed, created_at);
