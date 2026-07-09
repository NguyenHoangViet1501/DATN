-- Lich su import thue nhap khau: moi lan import 1 file = 1 job (import_tax_jobs). Cac dong thue
-- duoc gan batch_id = job.id de co the thu hoi (xoa mem) toan bo du lieu import cua cung 1 file,
-- tuong tu co che batch cua import gia (V39). Chi tiet canh bao (base chua co tren DB, dong bi bo)
-- luu o import_tax_job_details.

CREATE TABLE import_tax_jobs (
    id                BINARY(16)    NOT NULL,
    source_file       VARCHAR(255)  NULL,
    calc_type         VARCHAR(32)   NOT NULL COMMENT 'quantity|package',
    status            VARCHAR(16)   NOT NULL COMMENT 'PENDING|RUNNING|SUCCEEDED|FAILED',
    rows_total        INT           NOT NULL DEFAULT 0,
    variants_priced   INT           NOT NULL DEFAULT 0 COMMENT 'so variant cap nhat thue da co',
    variants_created  INT           NOT NULL DEFAULT 0 COMMENT 'so variant tao moi cau hinh thue',
    products_not_found INT          NOT NULL DEFAULT 0 COMMENT 'so shortcode/base chua co tren DB',
    rows_skipped      INT           NOT NULL DEFAULT 0,
    error_message     VARCHAR(1000) NULL,
    skipped_reasons   VARCHAR(4000) NULL COMMENT 'cac ly do canh bao, noi bang newline (cat bot neu dai)',
    revoked_at        DATETIME(6)   NULL     COMMENT 'moc thu hoi: da xoa mem toan bo thue cua batch',
    version           BIGINT        NOT NULL DEFAULT 0,
    created_at        DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    started_at        DATETIME(6)   NULL,
    finished_at       DATETIME(6)   NULL,
    updated_at        DATETIME(6)   NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_import_tax_job_created_at (created_at),
    INDEX idx_import_tax_job_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE import_tax_job_details (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    job_id             BINARY(16)   NOT NULL COMMENT 'loose ref -> import_tax_jobs.id',
    detail_type        VARCHAR(24)  NOT NULL COMMENT 'PRODUCT_NOT_FOUND|SKIPPED',
    shortcode          VARCHAR(64)  NULL,
    product_name       VARCHAR(255) NULL,
    size_name          VARCHAR(64)  NULL,
    color_name         VARCHAR(64)  NULL,
    location_id        VARCHAR(64)  CHARACTER SET ascii COLLATE ascii_bin NULL,
    sku                VARCHAR(64)  NULL,
    variant_id         VARCHAR(64)  CHARACTER SET ascii COLLATE ascii_bin NULL,
    row_number_in_file INT          NULL,
    reason             VARCHAR(500) NULL,
    created_at         DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_import_tax_detail_job (job_id),
    INDEX idx_import_tax_detail_type (job_id, detail_type)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Gan moi dong thue vao job import da tao/cap nhat no (de thu hoi theo batch).
ALTER TABLE variant_import_taxes
    ADD COLUMN batch_id BINARY(16) NULL COMMENT 'job import tao/cap nhat ban nay' AFTER calc_type,
    ADD INDEX idx_variant_import_tax_batch (batch_id);
