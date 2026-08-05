-- Tab "Invoice theo tháng" chuyển từ bảng GỘP tự động (union sale_report_records + cost_records)
-- sang một LUỒNG IMPORT RIÊNG: kế toán import chính file report của cả tháng, chỉ giữ đơn có
-- D_ORDER (ngày tạo đơn) trong tháng được chọn.
--
-- File import y hệt file đối soát giá vốn (cùng bộ cột) nên KHÔNG tạo bảng/luồng import mới: vẫn
-- lưu vào cost_import_jobs + cost_records, chỉ phân biệt bằng cột kind trên JOB. Nhờ vậy toàn bộ
-- parse / upsert / tính tổng theo package / ghi chú / xuất CSV dùng lại nguyên vẹn.
--
-- kind = 'COST_RECON' (mặc định) → lần đối soát giá vốn như trước; 'MONTHLY_INVOICE' → lần import
-- invoice theo tháng. DEFAULT giúp dữ liệu cũ không cần backfill (zero-downtime, §1.11).
-- MỌI query lấy dữ liệu từ lần đối soát giá vốn đã hoàn thành phải thêm kind = 'COST_RECON', nếu
-- không job invoice theo tháng sẽ tự làm nguồn dữ liệu cho chính nó.
ALTER TABLE cost_import_jobs
    ADD COLUMN kind VARCHAR(24) NOT NULL DEFAULT 'COST_RECON'
        COMMENT 'COST_RECON = doi soat gia von | MONTHLY_INVOICE = invoice theo thang',
    ADD COLUMN invoice_month DATE NULL
        COMMENT 'thang da chon luc import (ngay 01); chi dung cho kind=MONTHLY_INVOICE',
    ADD COLUMN invoice_filled_at DATETIME(6) NULL
        COMMENT 'lan cuoi bam nut fill hoa don (null = chua fill)',
    ADD COLUMN rows_out_of_month INT NOT NULL DEFAULT 0
        COMMENT 'so dong bi loai vi D_ORDER khong thuoc thang da chon',
    -- Danh sách job của 1 tab luôn lọc theo kind rồi sắp theo created_at desc.
    ADD INDEX idx_cost_import_job_kind (kind, created_at);
