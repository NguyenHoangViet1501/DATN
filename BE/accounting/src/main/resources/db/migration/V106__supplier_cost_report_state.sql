-- Bảng chi tiết đối soát giá vốn tự tính hiển thị ĐÚNG bộ cột của trang "Import report" → cần thêm
-- cột STATE của Sale report (trạng thái đơn do report ghi, vd "not proccesed").
-- CHỈ để hiển thị/lọc: giá vốn không đổi số theo trạng thái này (xem plan §6.4).
ALTER TABLE supplier_cost_records
    ADD COLUMN state VARCHAR(32) NULL COMMENT 'cột STATE của Sale report — chỉ hiển thị';
