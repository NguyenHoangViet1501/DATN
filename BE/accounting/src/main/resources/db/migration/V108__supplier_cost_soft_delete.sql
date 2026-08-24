-- Xoá MỀM 1 lần đối soát giá vốn tự tính (như luồng "Import report"): ẩn khỏi danh sách nhưng GIỮ
-- toàn bộ dòng đã tính để truy vết. Đối soát ĐÃ HOÀN THÀNH không xoá được (chặn ở service).
ALTER TABLE supplier_cost_import_jobs
    ADD COLUMN deleted    BIT(1)      NOT NULL DEFAULT b'0' COMMENT 'đã xoá mềm (ẩn khỏi danh sách)',
    ADD COLUMN deleted_at DATETIME(6) NULL;

-- Danh sách luôn lọc deleted = 0 → đưa cột này vào đầu index của truy vấn lịch sử.
CREATE INDEX idx_sup_cost_job_deleted ON supplier_cost_import_jobs (deleted, completed, created_at);
