-- Dữ liệu Sale report (đơn hàng + giá trị hệ thống) nạp từ CSV để phục vụ đối soát doanh thu.
-- Mỗi dòng = 1 line-item. Khóa nghiệp vụ (order_id, package_id, shipping_seq, sku): dữ liệu thật cho
-- thấy (order_id, sku) KHÔNG unique (1 đơn nhiều sản phẩm / cùng SKU ở nhiều package) → cần 4 cột.
-- DOANH THU TÍNH THEO payment_date (pay ngày nào tính ngày đó); order_date chỉ là ngày tạo đơn.
-- Cột curated phục vụ B1-B4; seller_tier/zone là snapshot điền ở bước đối soát (giai đoạn này NULL).
-- Giá trị hệ thống để đối soát: seller_paid(T), system_base_cost(V=Buyer Cost), shipping_fee(X), tax(Z).
CREATE TABLE sale_report_records (
    id                  BIGINT        NOT NULL AUTO_INCREMENT,
    -- khóa line-item
    order_id            VARCHAR(64)   CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    package_id          VARCHAR(64)   CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT '',
    shipping_seq        VARCHAR(16)   NOT NULL DEFAULT '',
    sku                 VARCHAR(64)   CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    -- định danh/SKU
    ff_sku              VARCHAR(64)   CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT 'BGP_FF_SKU - SKU fulfill để tra giá',
    product_name        VARCHAR(512)  NULL,
    order_ref           VARCHAR(255)  NULL,
    order_type          VARCHAR(32)   NULL,
    status              VARCHAR(32)   NULL,
    -- dimension đối soát
    seller_id           VARCHAR(64)   CHARACTER SET ascii COLLATE ascii_bin NULL,
    seller_email        VARCHAR(255)  NULL,
    partner_name        VARCHAR(128)  NULL COMMENT 'PARTNER_NAME (vd TSC TTS)',
    location_id         VARCHAR(64)   CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT 'resolve loose từ partner_name',
    shipping_method     VARCHAR(32)   NULL,
    shipping_group      VARCHAR(64)   NULL,
    country             VARCHAR(64)   NULL,
    add_state           VARCHAR(64)   NULL COMMENT 'ADD_STATE - có thể là chuỗi dài (vd East Dunbartonshire)',
    zip_code            VARCHAR(32)   NULL,
    qty                 INT           NULL,
    plf_version         VARCHAR(16)   NULL,
    -- JSON động
    side                JSON          NULL COMMENT '{"front":1,"back":1,"other":0}',
    addons              JSON          NULL COMMENT '{"PRIORITY":bool,"SCAN_LABEL":bool}',
    production_method   VARCHAR(32)   NULL,
    -- giá trị hệ thống (đối soát B2)
    seller_paid         DECIMAL(18,4) NULL COMMENT 'SELLER_PAID (T) - tổng',
    system_base_cost    DECIMAL(18,4) NULL COMMENT 'BUYER_COST (V) - base',
    system_shipping_fee DECIMAL(18,4) NULL COMMENT 'BUYER_SHIPPING_FEE (X)',
    system_tax          DECIMAL(18,4) NULL COMMENT 'TAX (Z)',
    buyer_paid          DECIMAL(18,4) NULL,
    -- ngày
    payment_date        DATETIME(6)   NULL COMMENT 'PAYMENT_DATE - NGÀY DOANH THU',
    order_date          DATETIME(6)   NULL COMMENT 'D_ORDER - chỉ là ngày tạo đơn',
    accepted_date       DATETIME(6)   NULL,
    shipped_date        DATETIME(6)   NULL,
    refund_amount       DECIMAL(18,4) NULL,
    refund_date         DATETIME(6)   NULL,
    -- trace thanh toán (B3)
    payment_method      VARCHAR(32)   NULL,
    transaction_id      VARCHAR(128)  NULL,
    tracking_code       VARCHAR(64)   NULL,
    -- snapshot (điền ở bước đối soát)
    seller_tier         INT           NULL,
    zone                VARCHAR(64)   NULL,
    -- audit
    import_job_id       BINARY(16)    NULL,
    source_file         VARCHAR(255)  NULL,
    version             BIGINT        NOT NULL DEFAULT 0,
    created_at          DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6)   NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_sale_report_lineitem UNIQUE (order_id, package_id, shipping_seq, sku),
    INDEX idx_sale_report_payment_date (payment_date),
    INDEX idx_sale_report_seller (seller_id),
    INDEX idx_sale_report_order (order_id),
    INDEX idx_sale_report_location (location_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
