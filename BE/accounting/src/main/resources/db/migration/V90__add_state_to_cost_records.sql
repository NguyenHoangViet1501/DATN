-- Đối soát giá vốn cần thấy trạng thái đơn bên report (cột STATE của file cũ / "Status" của file
-- mới): đơn not processed / refund thì số liệu giá vốn phải đọc khác đi, nên kế toán cần nhìn ngay
-- trên bảng. Giá trị CÓ SẴN trong file Sale report nên đọc thẳng lúc import (giống country /
-- shipping_method ở V85), không join sang sale_report_records.
-- Đặt tên là state (theo tên cột trong file report) để KHÔNG lẫn với recon_status đang có của bảng
-- này — recon_status là trạng thái ĐỐI SOÁT do mình suy ra, còn state là trạng thái đơn của report.
-- Độ dài lấy đúng theo sale_report_records.status (cùng nguồn dữ liệu) để không bị cắt chuỗi.
-- Dòng đã import trước đây để NULL — FE hiện "—" cho tới khi import lại file report.
ALTER TABLE cost_records
    ADD COLUMN state VARCHAR(32) NULL COMMENT 'Cot STATE / Status cua file report (trang thai don)' AFTER sup_sku;
