-- order_date = cột D_ORDER của file report cũ / "Created Date" của file mới (ngày TẠO đơn, khác
-- payment_date là ngày thanh toán). Import invoice theo tháng lọc đơn theo cột này; import đối soát
-- giá vốn cũng lưu luôn để đối chiếu, không dùng vào phép tính nào.
-- Dòng đã import trước đây để NULL (chỉ hiển thị/lọc, không ảnh hưởng đối soát).
ALTER TABLE cost_records
    ADD COLUMN order_date DATETIME(6) NULL
        COMMENT 'D_ORDER / Created Date - ngay tao don, dung de loc thang' AFTER payment_date,
    -- Nút "Fill hoá đơn" tra ngược từ cặp (order_id, package_id) của job theo tháng sang các dòng
    -- của lần đối soát giá vốn ĐÃ HOÀN THÀNH, có kèm khoảng payment_date → index composite đúng thứ
    -- tự cột này giữ query ở INDEX RANGE SCAN (§1.11). Index cũ idx_cost_record_order chỉ có
    -- order_id nên vẫn phải lọc lại package trong bộ nhớ.
    ADD INDEX idx_cost_record_order_package (order_id, package_id, payment_date);
