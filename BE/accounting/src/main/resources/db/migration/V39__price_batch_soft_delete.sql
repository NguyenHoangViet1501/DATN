-- Soft-delete + batch versioning cho giá (FACTORY/PROMOTION; MERGED không dùng nữa).
-- Mỗi lần import giá = 1 batch (= price_import_jobs.id). Khi import: bản cũ của đúng (variant,
-- price_source) bị chuyển active=0 (GIỮ lịch sử), bản mới insert active=1 + batch_id. Đối soát sẽ
-- truy ngược batch giá đã dùng. Đám active=0 cũng giải quyết luôn việc zone/giá cũ không bị xoá.
--
-- Bảo đảm "tối đa 1 bản active / khoá" bằng generated column active_marker: active→1, inactive→NULL.
-- MySQL cho nhiều NULL trong unique → nhiều bản cũ (NULL) cùng tồn tại, tối đa 1 bản active (=1).
-- Dữ liệu cũ: active=1 (mặc định), batch_id=NULL — coi là bản hiện hành, không vỡ unique (đang 1 bản/khoá).

ALTER TABLE variant_price_sheets
    ADD COLUMN batch_id      BINARY(16) NULL COMMENT 'job import tạo/ cập nhật bản này',
    ADD COLUMN active_marker INT GENERATED ALWAYS AS (IF(active, 1, NULL)) VIRTUAL,
    DROP INDEX uk_price_sheet_variant_source,
    ADD CONSTRAINT uk_price_sheet_active UNIQUE (variant_id, price_source, active_marker),
    ADD INDEX idx_price_sheet_batch (batch_id);

ALTER TABLE variant_tier_prices
    ADD COLUMN active        BIT(1)     NOT NULL DEFAULT b'1',
    ADD COLUMN batch_id      BINARY(16) NULL,
    ADD COLUMN active_marker INT GENERATED ALWAYS AS (IF(active, 1, NULL)) VIRTUAL,
    DROP INDEX uk_tier_variant_code_source,
    ADD CONSTRAINT uk_tier_active UNIQUE (variant_id, tier_code, price_source, active_marker),
    ADD INDEX idx_tier_batch (batch_id);

ALTER TABLE variant_side_fees
    ADD COLUMN active        BIT(1)     NOT NULL DEFAULT b'1',
    ADD COLUMN batch_id      BINARY(16) NULL,
    ADD COLUMN active_marker INT GENERATED ALWAYS AS (IF(active, 1, NULL)) VIRTUAL,
    DROP INDEX uk_side_fee_variant_type_source,
    ADD CONSTRAINT uk_side_fee_active UNIQUE (variant_id, fee_type, price_source, active_marker),
    ADD INDEX idx_side_fee_batch (batch_id);

ALTER TABLE variant_addon_fees
    ADD COLUMN active        BIT(1)     NOT NULL DEFAULT b'1',
    ADD COLUMN batch_id      BINARY(16) NULL,
    ADD COLUMN active_marker INT GENERATED ALWAYS AS (IF(active, 1, NULL)) VIRTUAL,
    DROP INDEX uk_addon_variant_type_source,
    ADD CONSTRAINT uk_addon_active UNIQUE (variant_id, addon_type, price_source, active_marker),
    ADD INDEX idx_addon_batch (batch_id);

ALTER TABLE variant_shipping_prices
    ADD COLUMN active        BIT(1)     NOT NULL DEFAULT b'1',
    ADD COLUMN batch_id      BINARY(16) NULL,
    ADD COLUMN active_marker INT GENERATED ALWAYS AS (IF(active, 1, NULL)) VIRTUAL,
    DROP INDEX uk_shipping_variant_method_zone_source,
    ADD CONSTRAINT uk_shipping_active UNIQUE (variant_id, method, zone, price_source, active_marker),
    ADD INDEX idx_shipping_batch (batch_id);
