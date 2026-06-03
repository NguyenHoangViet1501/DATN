-- Master: variant cụ thể (màu thật + size + sku) — nguồn hệ thống: S_SKU, S_SIZE_NAME, S_COLOR_NAME, S_ID_1.
-- KHÔNG lưu "All color" ở đây; "All color" chỉ là lệnh fan-out giá lúc import CSV.
-- sku map trực tiếp với BURGER_SKU trong sale report.
-- id giữ nguyên S_ID_1 gốc (chuỗi, phân biệt hoa/thường) như locations — không tự sinh UUID.
-- LOOSE COUPLING: KHÔNG FK. product_shortcode / location_id là cột ref logic (link qua nhau lúc query),
-- vì shortcode KHÔNG unique và import master không đảm bảo thứ tự/đủ ref. Giữ index để join nhanh.
CREATE TABLE product_variants (
    id                VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT 'S_ID_1 (id variant gốc)',
    product_shortcode VARCHAR(64) NOT NULL COMMENT 'S_SHORT_CODE — loose ref → products.shortcode (không FK)',
    location_id       VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT 'loose ref → locations.id (không FK)',
    sku               VARCHAR(64) NOT NULL COMMENT 'S_SKU = vd USGBC3001UL-Black-XS',
    size_name         VARCHAR(32) NULL     COMMENT 'S_SIZE_NAME',
    color_name        VARCHAR(64) NULL     COMMENT 'S_COLOR_NAME (màu thật)',
    active            BIT(1)      NOT NULL DEFAULT b'1',
    version           BIGINT      NOT NULL DEFAULT 0,
    created_at        DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at        DATETIME(6) NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_variant_sku_location UNIQUE (sku, location_id),
    INDEX idx_variant_lookup (product_shortcode, size_name, color_name),
    INDEX idx_variant_location (location_id),
    INDEX idx_variant_sku (sku)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
