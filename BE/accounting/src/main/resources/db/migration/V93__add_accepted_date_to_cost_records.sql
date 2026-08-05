-- accepted_date = cột D_ACCEPTED của file report cũ / "Date Accepted" của file mới (ngày đơn được
-- DUYỆT). Import invoice theo tháng chuyển sang lọc theo cột NÀY thay cho order_date (D_ORDER):
-- kế toán chốt hoá đơn theo ngày duyệt đơn, không phải ngày khách đặt.
--
-- order_date (V92) GIỮ LẠI: vẫn lưu để đối chiếu, chỉ không còn dùng làm điều kiện lọc. Không DROP
-- trong cùng deploy (§1.11 expand-and-contract).
-- Cột này chỉ hiển thị + lọc lúc import, KHÔNG tham gia phép tính đối soát nào; dòng đã import
-- trước đây để NULL.
ALTER TABLE cost_records
    ADD COLUMN accepted_date DATETIME(6) NULL
        COMMENT 'D_ACCEPTED / Date Accepted - ngay duyet don, dung de loc thang' AFTER order_date;
