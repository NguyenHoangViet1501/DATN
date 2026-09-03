-- BẢNG GIÁ TRẢ SUP (giá vốn xưởng) — file "Bảng giá Dev Vận hành 2026 - <xưởng>.csv".
-- Lưu như bảng giá bán (gắn theo product_variants.id, fan-out lúc import, loose ref KHÔNG FK) nhưng
-- ĐỂ RIÊNG bộ bảng supplier_*, KHÔNG dùng chung variant_* + price_source:
--   1) đối soát doanh thu nạp giá bằng findByVariantIdIn (lấy MỌI nguồn) rồi coi nguồn khác
--      PROMOTION là FACTORY → giá trả sup sẽ lọt vào đối soát doanh thu;
--   2) "Blank Price" là 1 giá duy nhất (không có bậc tier) → nhét vào variant_tier_prices phải bịa
--      thêm TierCode giả, trong khi TierCode đang được duyệt theo bậc seller.
-- Khác biệt về CỘT so với giá bán: thêm mã sup base + weight (oz/gram); Blank Price thay 6 bậc tier;
-- các cột mặt in tách riêng (Front/Back/Sleeve/Inside Neck Label); cột Label thay "Order with Label".
-- Xưởng khác TSC còn có ProActive Tracking + Shipping → giữ nguyên cấu trúc như bên giá bán.
--
-- CỬA SỔ HIỆU LỰC + LỊCH SỬ + THU HỒI: y hệt giá xưởng (V39/V55/V56) — mỗi lần import = 1 batch
-- (= supplier_price_import_jobs.id) mang window [apply_from, apply_to]; import lại cùng window thì
-- bản cũ về active=0 (giữ lịch sử); thu hồi job = tắt active toàn bộ batch.
-- Tối đa 1 bản active/khoá nhờ generated column active_marker (active→1, inactive→NULL; MySQL cho
-- nhiều NULL trong UNIQUE nên bản lịch sử cùng tồn tại thoải mái).

-- 1) Job import (async: POST trả 202 + job_id, worker nền chạy, client poll GET /{id}).
CREATE TABLE supplier_price_import_jobs (
    id               BINARY(16)    NOT NULL,
    source_file      VARCHAR(255)  NULL,
    apply_from       DATETIME(6)   NULL COMMENT 'START cửa sổ hiệu lực (bắt buộc khi submit)',
    apply_to         DATETIME(6)   NULL COMMENT 'END (tùy chọn); NULL = không hạn cuối',
    location_id      VARCHAR(64)   CHARACTER SET ascii COLLATE ascii_bin NULL,
    status           VARCHAR(16)   NOT NULL COMMENT 'PENDING|RUNNING|SUCCEEDED|FAILED',
    rows_total       INT           NOT NULL DEFAULT 0,
    variants_priced  INT           NOT NULL DEFAULT 0,
    variants_created INT           NOT NULL DEFAULT 0,
    products_created INT           NOT NULL DEFAULT 0,
    rows_skipped     INT           NOT NULL DEFAULT 0,
    error_message    VARCHAR(1000) NULL,
    skipped_reasons  VARCHAR(4000) NULL,
    created_variants VARCHAR(4000) NULL,
    revoked_at       DATETIME(6)   NULL COMMENT 'đã thu hồi: toàn bộ giá của batch về active=0',
    version          BIGINT        NOT NULL DEFAULT 0,
    created_at       DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    started_at       DATETIME(6)   NULL,
    finished_at      DATETIME(6)   NULL,
    updated_at       DATETIME(6)   NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_sup_job_status (status),
    INDEX idx_sup_job_created (created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- 2) Header + Blank Price: 1 dòng / (variant, window). Gộp luôn giá blank vì chỉ có 1 giá.
CREATE TABLE supplier_price_sheets (
    id                BIGINT        NOT NULL AUTO_INCREMENT,
    variant_id        VARCHAR(64)   CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT 'loose ref → product_variants.id',
    location_id       VARCHAR(64)   CHARACTER SET ascii COLLATE ascii_bin NULL     COMMENT 'loose ref → locations.id',
    product_shortcode VARCHAR(64)   NOT NULL,
    sup_base_code     VARCHAR(64)   NULL COMMENT 'cột "Mã Sup base" ("Na"/rỗng → NULL)',
    weight_oz         DECIMAL(10,3) NULL,
    weight_gram       DECIMAL(10,2) NULL,
    blank_price       DECIMAL(12,2) NULL COMMENT 'cột "Blank Price" (khối "Update" bên phải thắng)',
    apply_from        DATETIME(6)   NOT NULL COMMENT 'khóa window (bắt buộc)',
    apply_to          DATETIME(6)   NULL,
    source_file       VARCHAR(255)  NULL,
    active            BIT(1)        NOT NULL DEFAULT b'1',
    active_marker     INT GENERATED ALWAYS AS (IF(active, 1, NULL)) VIRTUAL,
    batch_id          BINARY(16)    NULL COMMENT '= supplier_price_import_jobs.id',
    version           BIGINT        NOT NULL DEFAULT 0,
    created_at        DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at        DATETIME(6)   NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_sup_sheet_active UNIQUE (variant_id, apply_from, active_marker),
    INDEX idx_sup_sheet_location (location_id),
    INDEX idx_sup_sheet_shortcode (product_shortcode),
    INDEX idx_sup_sheet_base_code (sup_base_code),
    INDEX idx_sup_sheet_batch (batch_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- 3) Phí mặt in — long format (tập cột đổi theo xưởng): FRONT_PRINT, BACK_PRINT, SLEEVE_PRINT,
--    INSIDE_NECK_LABEL…
CREATE TABLE supplier_print_fees (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    variant_id    VARCHAR(64)   CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    fee_type      VARCHAR(64)   NOT NULL COMMENT 'chuẩn hoá từ tên cột',
    amount        DECIMAL(12,2) NULL,
    apply_from    DATETIME(6)   NOT NULL,
    active        BIT(1)        NOT NULL DEFAULT b'1',
    active_marker INT GENERATED ALWAYS AS (IF(active, 1, NULL)) VIRTUAL,
    batch_id      BINARY(16)    NULL,
    version       BIGINT        NOT NULL DEFAULT 0,
    created_at    DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at    DATETIME(6)   NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_sup_print_active UNIQUE (variant_id, fee_type, apply_from, active_marker),
    INDEX idx_sup_print_variant (variant_id),
    INDEX idx_sup_print_batch (batch_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- 4) Dịch vụ thêm — long format: PRIORITY, ORDER_WITH_LABEL (cột "Label"), PACKING_SLIP,
--    GIFT_MESSAGE, STICKER_2X2…, PROACTIVE_TRACKING (xưởng khác). Cột 1 giá → chỉ first_amount.
CREATE TABLE supplier_addon_fees (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    variant_id    VARCHAR(64)   CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    addon_type    VARCHAR(64)   NOT NULL,
    first_amount  DECIMAL(12,2) NULL,
    adding_amount DECIMAL(12,2) NULL,
    apply_from    DATETIME(6)   NOT NULL,
    active        BIT(1)        NOT NULL DEFAULT b'1',
    active_marker INT GENERATED ALWAYS AS (IF(active, 1, NULL)) VIRTUAL,
    batch_id      BINARY(16)    NULL,
    version       BIGINT        NOT NULL DEFAULT 0,
    created_at    DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at    DATETIME(6)   NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_sup_addon_active UNIQUE (variant_id, addon_type, apply_from, active_marker),
    INDEX idx_sup_addon_variant (variant_id),
    INDEX idx_sup_addon_batch (batch_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- 5) Giá ship trả sup: method × zone × (1st/adding) — TSC không có, xưởng khác có (giống giá bán).
--    Membership zone (US_STATE / nhóm country) dùng chung bảng shipping_zone_members với
--    price_source = 'SUPPLIER'.
CREATE TABLE supplier_shipping_prices (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    variant_id    VARCHAR(64)   CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    method        VARCHAR(24)   NOT NULL COMMENT 'ECONOMY|STANDARD|EXPRESS|PRIORITY_EXPRESS',
    zone          VARCHAR(64)   NOT NULL COMMENT 'US|US_STATE|WW|C_<codes>',
    first_amount  DECIMAL(12,2) NULL,
    adding_amount DECIMAL(12,2) NULL,
    apply_from    DATETIME(6)   NOT NULL,
    active        BIT(1)        NOT NULL DEFAULT b'1',
    active_marker INT GENERATED ALWAYS AS (IF(active, 1, NULL)) VIRTUAL,
    batch_id      BINARY(16)    NULL,
    version       BIGINT        NOT NULL DEFAULT 0,
    created_at    DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at    DATETIME(6)   NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_sup_shipping_active UNIQUE (variant_id, method, zone, apply_from, active_marker),
    INDEX idx_sup_shipping_variant (variant_id),
    INDEX idx_sup_shipping_batch (batch_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
