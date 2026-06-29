-- Bảng giá bán import từ file "Giá bán <tag> - <location>.csv".
-- Giá gắn theo TỪNG product_variant.id (fan-out lúc import). Loose coupling: variant_id/location_id
-- KHÔNG FK (giống product_variants → products/locations). Tiền DECIMAL(12,2), rate DECIMAL(8,4).
-- *_type/method/zone để VARCHAR (không ENUM) để mở rộng theo nhà cung cấp; validate ở tầng Java.

-- 1) Header: thuộc tính 1-1 với variant (point, markup, tax, shipping group) + audit nguồn import.
CREATE TABLE variant_price_sheets (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    variant_id        VARCHAR(64)  CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT 'loose ref → product_variants.id',
    location_id       VARCHAR(64)  CHARACTER SET ascii COLLATE ascii_bin NULL     COMMENT 'loose ref → locations.id',
    product_shortcode VARCHAR(64)  NOT NULL COMMENT 'denormalize từ variant để tra cứu',
    point             DECIMAL(8,4) NULL,
    markup_rate       DECIMAL(8,4) NULL,
    tax               VARCHAR(64)  NULL,
    shipping_group    VARCHAR(32)  NULL,
    source_file       VARCHAR(255) NULL COMMENT 'tên file nguồn lần import gần nhất',
    active            BIT(1)       NOT NULL DEFAULT b'1',
    version           BIGINT       NOT NULL DEFAULT 0,
    created_at        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at        DATETIME(6)  NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_price_sheet_variant UNIQUE (variant_id),
    INDEX idx_price_sheet_location (location_id),
    INDEX idx_price_sheet_shortcode (product_shortcode)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- 2) Tier (Standard Price): 6 bậc giá bán / variant.
CREATE TABLE variant_tier_prices (
    id         BIGINT        NOT NULL AUTO_INCREMENT,
    variant_id VARCHAR(64)   CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    tier_code  VARCHAR(16)   NOT NULL COMMENT 'STARTER|BRONZE|SILVER|GOLD|PLATINUM|DIAMOND',
    price      DECIMAL(12,2) NOT NULL,
    version    BIGINT        NOT NULL DEFAULT 0,
    created_at DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6)   NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_tier_variant_code UNIQUE (variant_id, tier_code),
    INDEX idx_tier_variant (variant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- 3) Side fee (Second side price): tập cột THAY ĐỔI theo nhà cung cấp → long format, mỗi loại 1 dòng.
CREATE TABLE variant_side_fees (
    id         BIGINT        NOT NULL AUTO_INCREMENT,
    variant_id VARCHAR(64)   CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    fee_type   VARCHAR(64)   NOT NULL COMMENT 'chuẩn hoá từ tên cột: FRONT_BACK, SLEEVE, INSIDE_NECK_LABEL, YOKE, HOOD...',
    amount     DECIMAL(12,2) NULL,
    version    BIGINT        NOT NULL DEFAULT 0,
    created_at DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6)   NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_side_fee_variant_type UNIQUE (variant_id, fee_type),
    INDEX idx_side_fee_variant (variant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- 4) Addon (Additional Service): Priority + Order with Label (cặp 1st/adding) + ProActive Tracking.
CREATE TABLE variant_addon_fees (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    variant_id   VARCHAR(64)   CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    addon_type   VARCHAR(32)   NOT NULL COMMENT 'PRIORITY|ORDER_WITH_LABEL|PROACTIVE_TRACKING',
    first_amount DECIMAL(12,2) NULL COMMENT 'Surcharge 1st item (ProActive: dùng cột này)',
    adding_amount DECIMAL(12,2) NULL COMMENT 'Surcharge adding item (ProActive: NULL)',
    version      BIGINT        NOT NULL DEFAULT 0,
    created_at   DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at   DATETIME(6)   NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_addon_variant_type UNIQUE (variant_id, addon_type),
    INDEX idx_addon_variant (variant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- 5) Shipping price: method × zone × (1st/adding). Cột trùng theo mốc ngày → import giữ bản mới nhất.
CREATE TABLE variant_shipping_prices (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    variant_id    VARCHAR(64)   CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    method        VARCHAR(24)   NOT NULL COMMENT 'ECONOMY|STANDARD|EXPRESS|PRIORITY_EXPRESS',
    zone          VARCHAR(64)   NOT NULL COMMENT 'zone key động theo file: US|US_STATE|WW|C_<codes> (nhóm country)',
    first_amount  DECIMAL(12,2) NULL,
    adding_amount DECIMAL(12,2) NULL,
    version       BIGINT        NOT NULL DEFAULT 0,
    created_at    DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at    DATETIME(6)   NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_shipping_variant_method_zone UNIQUE (variant_id, method, zone),
    INDEX idx_shipping_variant (variant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
