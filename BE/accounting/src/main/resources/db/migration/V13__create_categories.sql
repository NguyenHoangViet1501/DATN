-- Master: category sản phẩm — nguồn hệ thống (productcsv export: CATEGORY_ID, CATEGORY_NAME).
-- id giữ nguyên CATEGORY_ID gốc (= S_CATALOG_ID trong base products) — không tự sinh.
-- Loose coupling: products.category_id là ref logic tới categories.id, KHÔNG FK.
CREATE TABLE categories (
    id          VARCHAR(64)  CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT 'CATEGORY_ID hệ nguồn (= S_CATALOG_ID)',
    name        VARCHAR(128) NOT NULL COMMENT 'CATEGORY_NAME',
    active      BIT(1)       NOT NULL DEFAULT b'1',
    version     BIGINT       NOT NULL DEFAULT 0,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6)  NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_categories_name (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
