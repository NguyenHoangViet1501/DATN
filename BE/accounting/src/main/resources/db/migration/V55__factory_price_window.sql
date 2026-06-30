-- Giá xưởng (FACTORY) theo CỬA SỔ THỜI GIAN: cho phép NHIỀU bản giá cùng hiệu lực / variant, mỗi bản
-- 1 window [apply_from, apply_to]. Đối soát chọn giá theo PAYMENT_DATE của đơn (window có apply_from
-- lớn nhất mà <= payment_date và (apply_to NULL hoặc >= payment_date); không khớp cận dưới → window
-- apply_from nhỏ nhất). Khác với V39 (1 bản active/variant): nay nới unique để window cùng tồn tại.
--
-- apply_from/apply_to đổi DATE → DATETIME(6) để nhập chính xác đến giờ. apply_to KHÔNG lặp ở 4 bảng
-- value (bound lấy từ header variant_price_sheets); value row chỉ giữ apply_from làm khóa window.
-- KM (PROMOTION) GIỮ NGUYÊN: apply_from thường NULL, dùng full-replace nên thực tế vẫn 1 bản active.
--
-- Backfill: mọi giá FACTORY đang active coi như window mở bắt đầu 2026-06-01 (apply_to NULL).

-- 1) Header: nới kiểu + đưa apply_from vào unique để nhiều window cùng active.
ALTER TABLE variant_price_sheets
    MODIFY COLUMN apply_from DATETIME(6) NULL,
    MODIFY COLUMN apply_to   DATETIME(6) NULL;

UPDATE variant_price_sheets
SET apply_from = '2026-06-01 00:00:00'
WHERE price_source = 'FACTORY' AND active = 1 AND apply_from IS NULL;

ALTER TABLE variant_price_sheets
    DROP INDEX uk_price_sheet_active,
    ADD CONSTRAINT uk_price_sheet_active UNIQUE (variant_id, price_source, apply_from, active_marker);

-- 2) Tier: thêm apply_from (window key) + backfill + nới unique. (TIER_6 nạp riêng — apply_from có
--    thể NULL, KHÔNG sao vì đối soát coi TIER_6 là base không theo window.)
ALTER TABLE variant_tier_prices
    ADD COLUMN apply_from DATETIME(6) NULL COMMENT 'window key (= variant_price_sheets.apply_from); NULL ở KM/TIER_6';

UPDATE variant_tier_prices
SET apply_from = '2026-06-01 00:00:00'
WHERE price_source = 'FACTORY' AND active = 1 AND apply_from IS NULL;

ALTER TABLE variant_tier_prices
    DROP INDEX uk_tier_active,
    ADD CONSTRAINT uk_tier_active UNIQUE (variant_id, tier_code, price_source, apply_from, active_marker);

-- 3) Side fee
ALTER TABLE variant_side_fees
    ADD COLUMN apply_from DATETIME(6) NULL COMMENT 'window key (= variant_price_sheets.apply_from); NULL ở KM';

UPDATE variant_side_fees
SET apply_from = '2026-06-01 00:00:00'
WHERE price_source = 'FACTORY' AND active = 1 AND apply_from IS NULL;

ALTER TABLE variant_side_fees
    DROP INDEX uk_side_fee_active,
    ADD CONSTRAINT uk_side_fee_active UNIQUE (variant_id, fee_type, price_source, apply_from, active_marker);

-- 4) Addon
ALTER TABLE variant_addon_fees
    ADD COLUMN apply_from DATETIME(6) NULL COMMENT 'window key (= variant_price_sheets.apply_from); NULL ở KM';

UPDATE variant_addon_fees
SET apply_from = '2026-06-01 00:00:00'
WHERE price_source = 'FACTORY' AND active = 1 AND apply_from IS NULL;

ALTER TABLE variant_addon_fees
    DROP INDEX uk_addon_active,
    ADD CONSTRAINT uk_addon_active UNIQUE (variant_id, addon_type, price_source, apply_from, active_marker);

-- 5) Shipping
ALTER TABLE variant_shipping_prices
    ADD COLUMN apply_from DATETIME(6) NULL COMMENT 'window key (= variant_price_sheets.apply_from); NULL ở KM';

UPDATE variant_shipping_prices
SET apply_from = '2026-06-01 00:00:00'
WHERE price_source = 'FACTORY' AND active = 1 AND apply_from IS NULL;

ALTER TABLE variant_shipping_prices
    DROP INDEX uk_shipping_active,
    ADD CONSTRAINT uk_shipping_active UNIQUE (variant_id, method, zone, price_source, apply_from, active_marker);
