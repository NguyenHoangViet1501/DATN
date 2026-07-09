-- Tao bang luu tru thue nhap khau US/WW rieng biet theo variant
CREATE TABLE variant_import_taxes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    variant_id VARCHAR(64) NOT NULL,
    tax_us DECIMAL(12, 2) NULL COMMENT 'Muc thue nhap khau US',
    tax_ww DECIMAL(12, 2) NULL COMMENT 'Muc thue nhap khau WW',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uq_variant_import_tax (variant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Bang luu tru thue nhap khau US/WW rieng biet theo variant';
