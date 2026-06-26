-- Lưu kết quả áp file XƯỞNG khi import kèm cùng lúc với report (luồng async) để dialog hiển thị số
-- khớp/không khớp. NULL = job không kèm file xưởng (bổ sung sau qua endpoint riêng).
ALTER TABLE cost_import_jobs
    ADD COLUMN workshop_total     INT NULL COMMENT 'Tong dong job khi ap file xuong',
    ADD COLUMN workshop_matched   INT NULL COMMENT 'So dong khop PackageID voi file xuong',
    ADD COLUMN workshop_unmatched INT NULL COMMENT 'So dong khong khop file xuong';
