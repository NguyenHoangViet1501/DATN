-- Map tên nước (cột COUNTRY trong sale report — tên tiếng Anh đầy đủ vd "United Kingdom")
-- → mã ISO-2 (vd "GB") để khớp shipping_zone_members.member_code khi resolve zone ship.
-- Chỉ các nước CÓ zone ship riêng mới cần map; nước khác để resolver fallback WW.
-- country_name lưu UPPERCASE → tra không phân biệt hoa thường. Loose coupling: không FK.
CREATE TABLE country_aliases (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    country_name VARCHAR(128) NOT NULL COMMENT 'tên nước UPPERCASE (vd UNITED KINGDOM) = sale_report.country',
    iso2         VARCHAR(2)   CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT 'mã ISO-2 (vd GB) = shipping_zone_members.member_code',
    version      BIGINT       NOT NULL DEFAULT 0,
    created_at   DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at   DATETIME(6)  NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_country_alias_name UNIQUE (country_name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
