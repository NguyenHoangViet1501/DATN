-- Đối soát giá vốn cần xem thêm nước nhận và phương thức ship của đơn (kế toán đối chiếu phí ship
-- xưởng theo tuyến). Hai giá trị này CÓ SẴN trong file Sale report (cột COUNTRY và S_SHIPPING_METHOD)
-- nên đọc thẳng lúc import, không phải join sang sale_report_records.
-- Độ dài cột lấy đúng theo sale_report_records (cùng nguồn dữ liệu) để không bị cắt chuỗi.
ALTER TABLE cost_records
    ADD COLUMN country         VARCHAR(64) NULL COMMENT 'Cot COUNTRY cua file report (nuoc nhan hang)' AFTER sup_sku,
    ADD COLUMN shipping_method VARCHAR(32) NULL COMMENT 'Cot S_SHIPPING_METHOD cua file report' AFTER country;
