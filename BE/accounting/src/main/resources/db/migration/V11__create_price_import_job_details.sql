-- Chi tiết từng mục của 1 job import: product/variant được tạo mới, hoặc dòng bị bỏ qua — lưu đủ
-- trường (shortcode, tên product, size, color, location, sku) để tra cứu/đối soát. row_number_in_file
-- = số dòng trong file nguồn (row_number là từ khoá MySQL nên đặt tên khác).
CREATE TABLE price_import_job_details (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    job_id             BINARY(16)   NOT NULL COMMENT 'loose ref → price_import_jobs.id',
    detail_type        VARCHAR(24)  NOT NULL COMMENT 'CREATED_PRODUCT|CREATED_VARIANT|SKIPPED',
    shortcode          VARCHAR(64)  NULL,
    product_name       VARCHAR(255) NULL,
    size_name          VARCHAR(64)  NULL,
    color_name         VARCHAR(64)  NULL,
    location_id        VARCHAR(64)  CHARACTER SET ascii COLLATE ascii_bin NULL,
    sku                VARCHAR(64)  NULL,
    variant_id         VARCHAR(64)  CHARACTER SET ascii COLLATE ascii_bin NULL,
    row_number_in_file INT          NULL,
    reason             VARCHAR(500) NULL COMMENT 'lý do (cho SKIPPED)',
    created_at         DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_job_detail_job (job_id),
    INDEX idx_job_detail_type (job_id, detail_type)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
