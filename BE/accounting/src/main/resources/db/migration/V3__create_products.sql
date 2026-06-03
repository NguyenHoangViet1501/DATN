-- Master: product template theo shortcode (nguồn hệ thống: S_SHORT_CODE, S_NAME_1) — import thủ công.
-- shortcode KHÔNG unique: cùng 1 shortcode có thể ứng nhiều dòng (phân biệt thật sự ở sku theo location).
-- id là UUID surrogate (export products không có id riêng). Loose coupling: không FK ra/vào bảng này.
CREATE TABLE products (
    id          BINARY(16)   NOT NULL,
    shortcode   VARCHAR(64)  NOT NULL COMMENT 'S_SHORT_CODE (có thể trùng)',
    name        VARCHAR(255) NOT NULL COMMENT 'S_NAME_1',
    category    VARCHAR(128) NULL,
    active      BIT(1)       NOT NULL DEFAULT b'1',
    version     BIGINT       NOT NULL DEFAULT 0,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6)  NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_products_shortcode (shortcode)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
