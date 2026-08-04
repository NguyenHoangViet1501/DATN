-- Xoá mềm 1 lần đối soát (report import sai / không cần nữa): deleted=1 → ẩn khỏi danh sách ở FE
-- nhưng GIỮ nguyên dữ liệu đã import (sale_report_records / cost_records) để truy vết. Đối soát đã
-- HOÀN THÀNH (completed=1) không xoá được — chặn ở service, cột này chỉ lưu trạng thái.
ALTER TABLE sale_report_import_jobs
    ADD COLUMN deleted TINYINT(1) NOT NULL DEFAULT 0 COMMENT 'xoá mềm lần đối soát (1=ẩn)',
    ADD COLUMN deleted_at DATETIME(6) NULL COMMENT 'thời điểm xoá mềm (null = chưa xoá)';

ALTER TABLE cost_import_jobs
    ADD COLUMN deleted TINYINT(1) NOT NULL DEFAULT 0 COMMENT 'xoá mềm lần đối soát (1=ẩn)',
    ADD COLUMN deleted_at DATETIME(6) NULL COMMENT 'thời điểm xoá mềm (null = chưa xoá)';
