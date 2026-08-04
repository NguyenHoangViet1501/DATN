-- Đánh dấu 1 lần đối soát giá vốn ĐÃ HOÀN THÀNH → tách tab "đã hoàn thành" / "chưa hoàn thành" ở FE
-- (mirror sale_report_import_jobs, V64). completed=false mặc định; completed_at ghi mốc bấm hoàn thành.
ALTER TABLE cost_import_jobs
    ADD COLUMN completed    BOOLEAN     NOT NULL DEFAULT FALSE,
    ADD COLUMN completed_at DATETIME(6) NULL;
