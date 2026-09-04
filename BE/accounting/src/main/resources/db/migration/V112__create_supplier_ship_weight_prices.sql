-- Giá ship trả sup TÍNH THEO CÂN (bậc trần gram) — tách bảng riêng vì giá KHÔNG phụ thuộc variant:
-- khoá là (xưởng, nước nhận, nhóm sản phẩm, bậc cân). Nhồi vào supplier_shipping_prices (khoá theo
-- variant_id) sẽ phải nhân bản cho từng variant: 2.618 variant x 7 zone x 11 bậc x 2 đợt ~ 400k
-- dòng, trong khi ở đây chỉ ~1.4k dòng.
--
-- Hình dạng soi theo bảng của hệ thống nguồn (sup_ship: dest_country, product_category,
-- weight_g_max, price) để sau này lấy dữ liệu trực tiếp từ đó chỉ là map cột.
CREATE TABLE supplier_ship_weight_prices
(
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    workshop_key  VARCHAR(64)   NOT NULL COMMENT 'Tag/tên xưởng chọn khi import (Rocky, Rocky UK...)',
    dest_country  VARCHAR(8)    NOT NULL COMMENT 'ISO2 nước nhận; WW = phần còn lại',
    country_label VARCHAR(128)  NULL COMMENT 'Tên nước ghi trong file (chỉ để hiển thị)',
    product_group VARCHAR(64)   NOT NULL COMMENT 'ALL | POSTER | OTHER_PRODUCTS...',
    product_label VARCHAR(64)   NULL COMMENT 'Nhãn cột Product trong file (hiển thị)',
    weight_g_max  INT           NOT NULL COMMENT 'Trần cân của bậc, theo GRAM (249 = <= 249g)',
    price         DECIMAL(12, 2) NOT NULL,
    apply_from    DATETIME(6)   NOT NULL COMMENT 'Khoá đợt giá (nhập ở form import)',
    apply_to      DATETIME(6)   NULL,
    source_file   VARCHAR(255)  NULL,
    active        BIT(1)        NOT NULL DEFAULT b'1',
    active_marker INT GENERATED ALWAYS AS (IF(active, 1, NULL)) VIRTUAL,
    batch_id      BINARY(16)    NULL,
    version       BIGINT        NOT NULL DEFAULT 0,
    created_at    DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at    DATETIME(6)   NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_sup_ship_weight_active UNIQUE (workshop_key, dest_country, product_group,
                                                 weight_g_max, apply_from, active_marker),
    INDEX idx_sup_ship_weight_workshop (workshop_key, apply_from),
    INDEX idx_sup_ship_weight_batch (batch_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
