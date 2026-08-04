-- Cap nhat bang variant_import_taxes de ho tro 2 loai tinh thue: quantity va package
ALTER TABLE variant_import_taxes
    ADD COLUMN calc_type VARCHAR(32) NOT NULL DEFAULT 'quantity' COMMENT 'Loai tinh thue: quantity, package' AFTER variant_id,
    ADD COLUMN tax_eu DECIMAL(12, 2) NULL COMMENT 'Muc thue nhap khau EU' AFTER tax_us;

-- Drop unique constraint cu va tao unique constraint moi gom (variant_id, calc_type)
ALTER TABLE variant_import_taxes
    DROP INDEX uq_variant_import_tax,
    ADD UNIQUE KEY uq_variant_import_tax_type (variant_id, calc_type);
