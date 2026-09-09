-- Thêm loại PRICE_WINDOW (đối soát lại theo một đợt bảng giá) vào cột kind của lịch sử.
-- Giá trị enum lưu dạng chuỗi nên chỉ cần cập nhật COMMENT cho khớp thực tế, không đổi cấu trúc.
ALTER TABLE supplier_cost_supplement_batches
    MODIFY COLUMN kind VARCHAR(16) NOT NULL
        COMMENT 'REPORT = sale report | WORKSHOP = file xuong | PRICE_WINDOW = doi soat lai theo bang gia';
