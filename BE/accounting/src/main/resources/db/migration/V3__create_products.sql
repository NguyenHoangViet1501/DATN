-- Master: product template — nguồn hệ thống là base export EXPORT_TABLE (S_ID, S_NAME, S_CATALOG_ID, S_SHORT_CODE, CATALOG).
-- id = S_ID gốc của hệ nguồn (chuỗi, phân biệt hoa/thường) như product_variants/locations — KHÔNG tự sinh UUID.
--   Riêng product tạo lúc import giá (shortcode chưa có) dùng id prefix 'GEN-' (xem VariantResolver).
-- shortcode UNIQUE: base export đảm bảo 1 shortcode = 1 product (export cũ trùng chỉ là dữ liệu lặp).
-- DB nguồn gọi là "catalog" nhưng ở đây dùng dữ liệu CSV gọi là "category" → đặt tên cột theo category.
-- Loose coupling: category_id là ref logic tới categories.id, KHÔNG FK ra/vào bảng này.
CREATE TABLE products (
    id          VARCHAR(64)  CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT 'S_ID gốc; runtime tạo mới dùng prefix GEN-',
    shortcode   VARCHAR(64)  NOT NULL COMMENT 'S_SHORT_CODE (UNIQUE theo base export)',
    name        VARCHAR(255) NOT NULL COMMENT 'S_NAME',
    category     VARCHAR(128) NULL     COMMENT 'CATEGORY_NAME — tên nhóm (Accessories, Decoration, ...)',
    category_id  VARCHAR(64)  CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT 'CATEGORY_ID (= S_CATALOG_ID) — loose ref tới categories.id, không FK',
    active      BIT(1)       NOT NULL DEFAULT b'1',
    version     BIGINT       NOT NULL DEFAULT 0,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6)  NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_products_shortcode (shortcode),
    INDEX idx_products_category (category_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
