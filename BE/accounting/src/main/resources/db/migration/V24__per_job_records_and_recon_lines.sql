-- (1) GIỮ LỊCH SỬ TỪNG LẦN IMPORT: trước đây sale_report_records khoá theo (order,package,seq,sku)
-- KHÔNG gồm import_job_id → re-import cùng đơn ghi đè cùng dòng + dời sang job mới ⇒ job cũ mất dữ
-- liệu. Đổi khoá unique để gồm import_job_id: mỗi lần import = bộ dòng RIÊNG gắn job đó.
ALTER TABLE sale_report_records
    DROP INDEX uk_sale_report_lineitem,
    ADD CONSTRAINT uk_sale_report_lineitem_job
        UNIQUE (import_job_id, order_id, package_id, shipping_seq, sku);

-- (2) SNAPSHOT đối soát theo TỪNG DÒNG (child của job) — đóng băng kết quả per-line để hiển thị
-- giống bảng tính kế toán (mỗi dòng có base/ship/scan/tổng tự tính riêng). order_reconciliation_results
-- (order-level) vẫn giữ cho tóm tắt; bảng này là chi tiết dòng.
CREATE TABLE order_reconciliation_line_results (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    job_id        BINARY(16)    NOT NULL,
    order_id      VARCHAR(64)   NOT NULL,
    package_id    VARCHAR(64)   NOT NULL DEFAULT '',
    shipping_seq  VARCHAR(16)   NOT NULL DEFAULT '',
    sku           VARCHAR(128)  NOT NULL,
    qty           INT           NULL,
    base_self     DECIMAL(12,2) NULL COMMENT '(tier+print)*qty + priority + order_with_label',
    ship_self     DECIMAL(12,2) NULL COMMENT 'ship dòng: dòng "first" của group = first+adding*(qty-1), còn lại adding*qty',
    scan_self     DECIMAL(12,2) NULL,
    line_total    DECIMAL(12,2) NULL COMMENT 'base_self + ship_self + scan_self',
    priced        BIT(1)        NOT NULL DEFAULT b'1' COMMENT '0 = thiếu giá (MISSING_PRICE)',
    note          VARCHAR(255)  NULL,
    created_at    DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_recon_line_job (job_id),
    INDEX idx_recon_line_job_order (job_id, order_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
