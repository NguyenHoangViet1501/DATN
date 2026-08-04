-- Đánh dấu 1 lần đối soát ĐÃ HOÀN THÀNH → tách tab "đã hoàn thành" / "chưa hoàn thành" ở FE.
-- completed = false mặc định (job mới luôn ở "chưa hoàn thành"); completed_at ghi thời điểm bấm hoàn thành.
ALTER TABLE sale_report_import_jobs
    ADD COLUMN completed BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN completed_at DATETIME(6) NULL;
