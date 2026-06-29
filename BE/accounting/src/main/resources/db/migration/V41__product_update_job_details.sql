-- Lịch sử CHI TIẾT từng thay đổi của 1 job "Update sản phẩm" (xem lại đã update cái gì và như nào).
-- Append-only, gắn theo job_id (= product_update_jobs.id). field/old_value/new_value cho thay đổi
-- field-level (đổi sku, đổi tag location...).
CREATE TABLE product_update_job_details (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    job_id             BINARY(16)   NOT NULL,
    action             VARCHAR(24)  NOT NULL,
    row_number_in_file INT          NULL,
    shortcode          VARCHAR(64)  NULL,
    sku                VARCHAR(64)  NULL,
    variant_id         VARCHAR(64)  NULL,
    location_id        VARCHAR(64)  NULL,
    field              VARCHAR(32)  NULL,
    old_value          VARCHAR(255) NULL,
    new_value          VARCHAR(255) NULL,
    note               VARCHAR(500) NULL,
    created_at         DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_pu_detail_job (job_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
