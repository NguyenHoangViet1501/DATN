-- Thêm cột locations_updated cho bảng product_update_jobs — đếm số location đã cập nhật
-- tag/name/info khi import file update sản phẩm (trước đó chỉ đếm tạo mới).
ALTER TABLE product_update_jobs ADD COLUMN locations_updated INT NOT NULL DEFAULT 0 AFTER locations_created;
