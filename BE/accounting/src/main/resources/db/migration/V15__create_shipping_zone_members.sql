-- Membership zone ship theo TỪNG file giá (scope = tag, vd "Matterhorn"). KHÔNG seed cứng:
-- mỗi file định nghĩa bộ zone riêng trong header (vd US_STATE Matterhorn 11 mã, Grand 8 mã;
-- file EU có nhóm country "NL,AT,FR"...) → parser đọc header, import ghi đè theo tag.
-- 1 tag map ra nhiều location (Matterhorn = {TSC, TSC TTS}) nhưng CHỈ lưu 1 bộ/ tag (không nhân bản).
-- Mỗi mã (state vd AK / country vd NL) → zone_key (khớp variant_shipping_prices.zone).
-- US (đất liền) & WW (catch-all) KHÔNG lưu — resolver fallback. Loose coupling: tag KHÔNG FK.
CREATE TABLE shipping_zone_members (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    tag         VARCHAR(64) NOT NULL COMMENT 'tag file giá = locations.tag (vd Matterhorn) — scope zone',
    member_code VARCHAR(8)  CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT 'state code (AK) hoặc country code (NL)',
    zone_key    VARCHAR(64) NOT NULL COMMENT 'US_STATE | C_<codes> — trỏ variant_shipping_prices.zone',
    kind        VARCHAR(16) NOT NULL COMMENT 'US_STATE | COUNTRY',
    version     BIGINT      NOT NULL DEFAULT 0,
    created_at  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6) NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_zone_member_tag_code UNIQUE (tag, member_code),
    INDEX idx_zone_member_tag (tag)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
