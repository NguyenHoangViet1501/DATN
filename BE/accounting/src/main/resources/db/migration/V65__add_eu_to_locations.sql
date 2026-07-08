-- Đánh dấu xưởng (location) thuộc khu vực EU → phục vụ tính tax (VAT EU/UK) sắp cập nhật.
-- eu = false mặc định (chưa xác định là EU); cờ này đặt theo tag ở màn Quản lý xưởng.
ALTER TABLE locations
    ADD COLUMN eu BOOLEAN NOT NULL DEFAULT FALSE COMMENT 'Xưởng thuộc khu vực EU (dùng cho tính tax)';
