-- Theo dõi job "Update sản phẩm" (ASYNC §1.21, mirror sale_report_import_jobs). Endpoint trả 202 +
-- job_id; worker nền đối chiếu file master (LOCATION/PRODUCT/CATEGORY/VARIANT) — tạo mới bản ghi còn
-- thiếu, update SKU cho variant đã có (KHÔNG đụng bảng giá). Client poll GET /api/v1/product-updates/{id}.
CREATE TABLE product_update_jobs (
    id                  BINARY(16)    NOT NULL,
    source_file         VARCHAR(255)  NULL,
    status              VARCHAR(16)   NOT NULL COMMENT 'PENDING|RUNNING|SUCCEEDED|FAILED',
    rows_total          INT           NOT NULL DEFAULT 0,
    variants_created    INT           NOT NULL DEFAULT 0,
    variants_updated    INT           NOT NULL DEFAULT 0 COMMENT 'variant đã có → đổi SKU mới',
    variants_unchanged  INT           NOT NULL DEFAULT 0 COMMENT 'variant đã có, SKU không đổi',
    products_created    INT           NOT NULL DEFAULT 0,
    categories_created  INT           NOT NULL DEFAULT 0,
    locations_created   INT           NOT NULL DEFAULT 0,
    rows_skipped        INT           NOT NULL DEFAULT 0 COMMENT 'thiếu khóa hoặc size/màu không khớp',
    error_message       VARCHAR(1000) NULL,
    skipped_reasons     VARCHAR(4000) NULL COMMENT 'lý do bỏ qua, nối bằng newline (cắt bớt nếu dài)',
    version             BIGINT        NOT NULL DEFAULT 0,
    created_at          DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    started_at          DATETIME(6)   NULL,
    finished_at         DATETIME(6)   NULL,
    updated_at          DATETIME(6)   NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_product_update_job_status (status),
    INDEX idx_product_update_job_created (created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
