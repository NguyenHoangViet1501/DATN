-- Phân biệt GIÁ XƯỞNG (FACTORY) và GIÁ KHUYẾN MÃI (PROMOTION) trên cùng bộ bảng variant_*.
-- Giá KM (file CTKM, cùng format file giá xưởng) import vào đây với price_source=PROMOTION; giá
-- xưởng cũ mặc định FACTORY. Đối soát tra PROMOTION trước, không có mới tới FACTORY (đè TOÀN BỘ
-- variant). Dữ liệu cũ → FACTORY. Mở rộng unique key để 2 nguồn cùng tồn tại theo (variant, ...).

ALTER TABLE variant_price_sheets
    ADD COLUMN price_source VARCHAR(16) NOT NULL DEFAULT 'FACTORY'
        COMMENT 'FACTORY | PROMOTION' AFTER product_shortcode,
    DROP INDEX uk_price_sheet_variant,
    ADD CONSTRAINT uk_price_sheet_variant_source UNIQUE (variant_id, price_source);

ALTER TABLE variant_tier_prices
    ADD COLUMN price_source VARCHAR(16) NOT NULL DEFAULT 'FACTORY'
        COMMENT 'FACTORY | PROMOTION' AFTER tier_code,
    DROP INDEX uk_tier_variant_code,
    ADD CONSTRAINT uk_tier_variant_code_source UNIQUE (variant_id, tier_code, price_source);

ALTER TABLE variant_side_fees
    ADD COLUMN price_source VARCHAR(16) NOT NULL DEFAULT 'FACTORY'
        COMMENT 'FACTORY | PROMOTION' AFTER fee_type,
    DROP INDEX uk_side_fee_variant_type,
    ADD CONSTRAINT uk_side_fee_variant_type_source UNIQUE (variant_id, fee_type, price_source);

ALTER TABLE variant_addon_fees
    ADD COLUMN price_source VARCHAR(16) NOT NULL DEFAULT 'FACTORY'
        COMMENT 'FACTORY | PROMOTION' AFTER addon_type,
    DROP INDEX uk_addon_variant_type,
    ADD CONSTRAINT uk_addon_variant_type_source UNIQUE (variant_id, addon_type, price_source);

ALTER TABLE variant_shipping_prices
    ADD COLUMN price_source VARCHAR(16) NOT NULL DEFAULT 'FACTORY'
        COMMENT 'FACTORY | PROMOTION' AFTER zone,
    DROP INDEX uk_shipping_variant_method_zone,
    ADD CONSTRAINT uk_shipping_variant_method_zone_source
        UNIQUE (variant_id, method, zone, price_source);
