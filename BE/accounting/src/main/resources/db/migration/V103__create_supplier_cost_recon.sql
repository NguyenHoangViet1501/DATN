-- ĐỐI SOÁT GIÁ VỐN TỰ TÍNH — luồng RIÊNG, không dùng chung `cost_import_jobs` / `cost_records`.
-- Khác luồng cũ ở vế "phải trả": cũ lấy SUP_COST/SUP_SHIPPING_FEE/SUP_LABEL_COST/SUP_TAX_COST từ
-- Sale report; luồng này TỰ TÍNH từ bảng giá trả sup (supplier_*) theo công thức riêng từng xưởng
-- (xem costreport/calc). Vế "đã trả" giữ nguyên: tổng theo PACKAGE của file invoice xưởng.
--
-- Sale report ở đây đọc ĐỦ cột như đối soát doanh thu (sku, qty, số mặt in, dịch vụ, nước/bang,
-- phương thức + nhóm ship, ngày) vì công thức cần chúng. Trạng thái đơn (refund / not processed)
-- KHÔNG lưu: giá vốn chỉ cần package có SKU hợp lệ và có giá.

CREATE TABLE supplier_cost_import_jobs (
    id                     BINARY(16)    NOT NULL,
    source_file            VARCHAR(255)  NULL COMMENT 'tên file Sale report',
    workshop_file          VARCHAR(255)  NULL COMMENT 'tên file invoice xưởng đã áp',
    status                 VARCHAR(16)   NOT NULL COMMENT 'PENDING|RUNNING|SUCCEEDED|FAILED',
    rows_total             INT           NOT NULL DEFAULT 0,
    rows_imported          INT           NOT NULL DEFAULT 0,
    rows_skipped           INT           NOT NULL DEFAULT 0,
    lines_missing_price    INT           NOT NULL DEFAULT 0 COMMENT 'dòng không tra được giá trả sup',
    packages_total         INT           NOT NULL DEFAULT 0,
    packages_matched       INT           NOT NULL DEFAULT 0,
    packages_mismatch      INT           NOT NULL DEFAULT 0,
    packages_missing_price INT           NOT NULL DEFAULT 0 COMMENT 'package bị loại khỏi đối soát vì thiếu giá',
    error_message          VARCHAR(1000) NULL,
    skipped_reasons        VARCHAR(4000) NULL,
    workshop_applied_at    DATETIME(6)   NULL,
    version                BIGINT        NOT NULL DEFAULT 0,
    created_at             DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    started_at             DATETIME(6)   NULL,
    finished_at            DATETIME(6)   NULL,
    updated_at             DATETIME(6)   NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_sup_cost_job_status (status),
    INDEX idx_sup_cost_job_created (created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE supplier_cost_records (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    import_job_id    BINARY(16)    NOT NULL,
    -- ----- khoá line-item (giống Sale report) -----
    order_id         VARCHAR(64)   NOT NULL,
    package_id       VARCHAR(64)   NOT NULL DEFAULT '',
    shipping_seq     VARCHAR(16)   NOT NULL DEFAULT '',
    sku              VARCHAR(64)   NOT NULL,
    ff_sku           VARCHAR(64)   NULL,
    -- ----- dữ kiện để tính (từ Sale report) -----
    variant_id       VARCHAR(64)   CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT 'loose ref → product_variants.id',
    location_id      VARCHAR(64)   CHARACTER SET ascii COLLATE ascii_bin NULL,
    workshop_tag     VARCHAR(64)   NULL COMMENT 'tag xưởng → chọn công thức tính',
    qty              INT           NOT NULL DEFAULT 1,
    side_front       INT           NOT NULL DEFAULT 0,
    side_back        INT           NOT NULL DEFAULT 0,
    side_other       INT           NOT NULL DEFAULT 0,
    svc_priority     BIT(1)        NOT NULL DEFAULT b'0',
    svc_label        BIT(1)        NOT NULL DEFAULT b'0',
    svc_proactive    BIT(1)        NOT NULL DEFAULT b'0',
    country          VARCHAR(64)   NULL,
    add_state        VARCHAR(64)   NULL,
    shipping_method  VARCHAR(32)   NULL,
    shipping_group   VARCHAR(64)   NULL,
    payment_date     DATETIME(6)   NULL,
    accepted_date    DATETIME(6)   NULL,
    -- ----- SỐ TỰ TÍNH theo bảng giá trả sup -----
    self_base        DECIMAL(18,4) NULL COMMENT '(blank + phí in) × qty + priority',
    self_print       DECIMAL(18,4) NULL COMMENT 'phần phí in trong base (1 sản phẩm)',
    self_priority    DECIMAL(18,4) NULL,
    self_ship        DECIMAL(18,4) NULL,
    self_label       DECIMAL(18,4) NULL COMMENT 'đã gồm ProActive',
    self_proactive   DECIMAL(18,4) NULL,
    self_tax         DECIMAL(18,4) NULL,
    self_total       DECIMAL(18,4) NULL,
    priced           BIT(1)        NOT NULL DEFAULT b'0' COMMENT '0 = không tra được giá',
    missing_reason   VARCHAR(255)  NULL,
    -- ----- SỐ XƯỞNG (file invoice, theo package — lặp trên mọi dòng của package) -----
    partner          VARCHAR(128)  NULL,
    base_cost        DECIMAL(18,4) NULL,
    shipping_fee     DECIMAL(18,4) NULL,
    label_fee        DECIMAL(18,4) NULL,
    tax_cost         DECIMAL(18,4) NULL,
    total_amount     DECIMAL(18,4) NULL,
    invoice_no       VARCHAR(128)  NULL,
    -- ----- Tổng TỰ TÍNH theo package + chênh lệch (lặp trên mọi dòng của package) -----
    pkg_self_base    DECIMAL(18,4) NULL,
    pkg_self_ship    DECIMAL(18,4) NULL,
    pkg_self_label   DECIMAL(18,4) NULL,
    pkg_self_tax     DECIMAL(18,4) NULL,
    pkg_self_total   DECIMAL(18,4) NULL,
    base_diff        DECIMAL(18,4) NULL,
    ship_diff        DECIMAL(18,4) NULL,
    label_diff       DECIMAL(18,4) NULL,
    tax_diff         DECIMAL(18,4) NULL,
    total_diff       DECIMAL(18,4) NULL,
    recon_status     VARCHAR(16)   NOT NULL DEFAULT 'NO_INFO'
        COMMENT 'MATCHED|MISMATCH|NO_INFO|MISSING_PRICE (thiếu giá → không đối soát)',
    source_file      VARCHAR(255)  NULL,
    version          BIGINT        NOT NULL DEFAULT 0,
    created_at       DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at       DATETIME(6)   NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_sup_cost_line (import_job_id, order_id, package_id, shipping_seq, sku),
    INDEX idx_sup_cost_job (import_job_id),
    INDEX idx_sup_cost_package (import_job_id, package_id),
    INDEX idx_sup_cost_order (order_id),
    INDEX idx_sup_cost_status (import_job_id, recon_status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
