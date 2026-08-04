-- Them cot deleted de ho tro xoa mem thue nhap khau
ALTER TABLE variant_import_taxes
    ADD COLUMN deleted TINYINT(1) NOT NULL DEFAULT 0
    COMMENT 'Co xoa mem: 0 = hoat dong, 1 = da xoa';
