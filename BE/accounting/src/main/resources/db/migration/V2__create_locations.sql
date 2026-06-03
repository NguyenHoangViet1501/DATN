-- Master: location/supplier (nguồn hệ thống: S_ID, S_NAME, S_INFO, S_TAG) — import thủ công.
-- id giữ nguyên S_ID gốc (chuỗi 16 ký tự, phân biệt hoa/thường) để map trực tiếp với product.
CREATE TABLE locations (
    id          VARCHAR(64)  CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT 'S_ID hệ thống (giữ nguyên ID gốc)',
    name        VARCHAR(255) NOT NULL COMMENT 'S_NAME',
    info        VARCHAR(255) NULL     COMMENT 'S_INFO',
    tag         VARCHAR(64)  NULL     COMMENT 'S_TAG',
    active      BIT(1)       NOT NULL DEFAULT b'1',
    version     BIGINT       NOT NULL DEFAULT 0,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6)  NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
