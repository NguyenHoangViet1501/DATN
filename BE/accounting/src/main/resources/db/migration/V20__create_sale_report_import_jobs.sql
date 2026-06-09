-- Theo dõi job import Sale report (ASYNC §1.21, mirror price_import_jobs). Endpoint trả 202 + job_id;
-- worker nền cập nhật trạng thái + kết quả; client poll GET /api/v1/sale-report-imports/{id}.
CREATE TABLE sale_report_import_jobs (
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
    INDEX idx_sale_report_job_status (status),
    INDEX idx_sale_report_job_created (created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
