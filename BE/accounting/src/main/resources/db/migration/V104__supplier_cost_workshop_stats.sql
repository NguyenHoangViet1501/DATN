-- Đối soát giá vốn tự tính: cho phép nạp FILE INVOICE XƯỞNG NGAY trong lần import (như luồng cũ)
-- → job phải lưu kết quả áp file để hiển thị lại: khớp bao nhiêu dòng, bao nhiêu dòng chưa có số
-- xưởng, và cảnh báo PackageID dính nhiều invoice khác nhau.
ALTER TABLE supplier_cost_import_jobs
    ADD COLUMN workshop_matched   INT           NULL COMMENT 'số dòng khớp PackageID với file xưởng',
    ADD COLUMN workshop_unmatched INT           NULL COMMENT 'số dòng report không có trong file xưởng',
    ADD COLUMN workshop_conflicts VARCHAR(4000) NULL COMMENT 'PackageID xuất hiện với nhiều invoice khác nhau (mỗi dòng 1 mục)';
