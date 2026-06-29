-- Đối soát giá vốn: job import + dòng dữ liệu giá vốn nhà cung cấp.
-- File import là Sale report (giống đối soát doanh thu) nhưng CHỈ lưu 6 cột:
--   S_ORDER_ID, PACKAGE_ID, BURGER_SKU, SUP_SKU, SUP_COST, SUP_SHIPPING_FEE.
-- Cơ chế ASYNC (§1.21, mirror sale_report_import_jobs): POST trả 202 + job_id; worker nền cập nhật
-- trạng thái; client poll GET /api/v1/cost-report-imports/{id}.
CREATE TABLE cost_import_jobs (
    id              BINARY(16)    NOT NULL,
    source_file     VARCHAR(255)  NULL,
    status          VARCHAR(16)   NOT NULL COMMENT 'PENDING|RUNNING|SUCCEEDED|FAILED',
    rows_total      INT           NOT NULL DEFAULT 0,
    rows_imported   INT           NOT NULL DEFAULT 0,
    rows_skipped    INT           NOT NULL DEFAULT 0,
    error_message   VARCHAR(1000) NULL,
    skipped_reasons VARCHAR(4000) NULL COMMENT 'lý do bỏ qua, nối bằng newline (cắt bớt nếu dài)',
    version         BIGINT        NOT NULL DEFAULT 0,
    created_at      DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    started_at      DATETIME(6)   NULL,
    finished_at     DATETIME(6)   NULL,
    updated_at      DATETIME(6)   NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_cost_import_job_status (status),
    INDEX idx_cost_import_job_created (created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Dòng giá vốn theo line-item. Upsert theo TỪNG JOB: khoá (import_job_id, order, package, burger_sku,
-- sup_sku) → re-import file giống nhau tạo JOB mới, giữ lịch sử từng lần import.
CREATE TABLE cost_records (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    order_id         VARCHAR(64)   NOT NULL,
    package_id       VARCHAR(64)   NOT NULL DEFAULT '',
    burger_sku       VARCHAR(64)   NOT NULL,
    sup_sku          VARCHAR(64)   NOT NULL DEFAULT '',
    sup_cost         DECIMAL(18, 4) NULL,
    sup_shipping_fee DECIMAL(18, 4) NULL,
    import_job_id    BINARY(16)    NULL,
    source_file      VARCHAR(255)  NULL,
    version          BIGINT        NOT NULL DEFAULT 0,
    created_at       DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at       DATETIME(6)   NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_cost_record_lineitem (import_job_id, order_id, package_id, burger_sku, sup_sku),
    INDEX idx_cost_record_job (import_job_id),
    INDEX idx_cost_record_order (order_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
