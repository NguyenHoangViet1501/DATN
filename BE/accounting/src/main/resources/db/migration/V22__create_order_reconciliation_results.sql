-- Snapshot KẾT QUẢ đối soát doanh thu theo từng order của 1 lần import (job).
-- Trước đây đối soát tính on-the-fly (không lưu) → đổi giá/re-import KM sẽ làm đổi kết quả đơn cũ.
-- Bảng này ĐÓNG BĂNG kết quả tại thời điểm import: worker tính ngay sau khi import xong rồi ghi vào
-- đây; trang chi tiết đọc snapshot (không tính lại) nên lịch sử ổn định dù giá đổi sau này.
-- 1 dòng = 1 order trong 1 job. Tiền DECIMAL(12,2). job_id loose ref → sale_report_import_jobs.id.
CREATE TABLE order_reconciliation_results (
    id                 BIGINT        NOT NULL AUTO_INCREMENT,
    job_id             BINARY(16)    NOT NULL,
    order_id           VARCHAR(64)   NOT NULL,
    seller_id          VARCHAR(64)   CHARACTER SET ascii COLLATE ascii_bin NULL,
    seller_tier        INT           NULL,
    partner_name       VARCHAR(255)  NULL,
    payment_date       DATETIME(6)   NULL,
    seller_paid_system DECIMAL(12,2) NULL COMMENT 'seller_paid hệ thống ghi (tổng order)',
    self_total         DECIMAL(12,2) NULL COMMENT 'tổng tự tính = base+ship+scan (NULL nếu MISSING_PRICE)',
    base_self          DECIMAL(12,2) NULL,
    ship_self          DECIMAL(12,2) NULL,
    scan_self          DECIMAL(12,2) NULL,
    diff               DECIMAL(12,2) NULL COMMENT 'self_total - seller_paid_system',
    status             VARCHAR(16)   NOT NULL COMMENT 'MATCHED | MISMATCH | MISSING_PRICE',
    created_at         DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_order_recon_job_order UNIQUE (job_id, order_id),
    INDEX idx_order_recon_job (job_id),
    INDEX idx_order_recon_job_status (job_id, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
