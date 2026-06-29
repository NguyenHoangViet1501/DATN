-- Lưu danh sách cảnh báo "PackageID đã đối soát với invoice khác" khi import kèm file xưởng (luồng
-- async) để dialog liệt kê. Mỗi dòng 1 cảnh báo, nối bằng newline (cắt bớt nếu dài). NULL = không có.
ALTER TABLE cost_import_jobs
    ADD COLUMN workshop_conflicts VARCHAR(4000) NULL COMMENT 'Canh bao PackageID trung invoice khac, noi bang newline';
