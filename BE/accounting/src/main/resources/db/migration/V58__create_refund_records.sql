-- Dòng refund import từ file "refund" (theo từng job đối soát). Dùng để cộng Refund quantity + Amount
-- refund vào báo cáo doanh thu nhóm xưởng (gom theo partner → sup). Re-import 1 job = ghi đè (xoá cũ).
-- Chỉ lưu dòng Refund Type = refund. quantity để DECIMAL vì file có dòng lẻ (0.5 = refund phí ship).

CREATE TABLE refund_records (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    job_id       BINARY(16)    NOT NULL COMMENT 'sale_report_import_jobs.id (gắn refund vào job đối soát)',
    order_id     VARCHAR(64)   NULL,
    partner_name VARCHAR(255)  NULL COMMENT 'tên xưởng thô từ file — gom nhóm ở tầng Java qua FactorySupResolver',
    quantity     DECIMAL(12,2) NOT NULL DEFAULT 0,
    amount       DECIMAL(12,2) NOT NULL DEFAULT 0,
    refund_date  DATE          NULL COMMENT 'cột Date của file (dùng lọc khoảng ngày như payment_date)',
    created_at   DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_refund_job (job_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
