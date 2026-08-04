-- Doi soat gia von chuyen sang so sanh THEO PACKAGE:
--  - Them shipping_seq vao khoa line-item de 2 kien cung (order, package, burger_sku, sup_sku)
--    nhung khac shipping_seq KHONG bi gop mat dong (vd 1 package 2 kien cung SKU).
--  - Them tong CMS theo package: pkg_base_cms = sum(sup_cost), pkg_ship_cms = sum(sup_shipping_fee).
--    total_cms doi nghia thanh TONG PACKAGE (pkg_base_cms + pkg_ship_cms). base_diff/ship_diff/
--    total_diff + recon_status tinh THEO PACKAGE (tong CMS package - gia xuong package).
ALTER TABLE cost_records
    ADD COLUMN shipping_seq VARCHAR(16)     NOT NULL DEFAULT '' AFTER sup_sku,
    ADD COLUMN pkg_base_cms DECIMAL(18, 4)  NULL COMMENT 'Tong base CMS theo package = sum(sup_cost)',
    ADD COLUMN pkg_ship_cms DECIMAL(18, 4)  NULL COMMENT 'Tong ship CMS theo package = sum(sup_shipping_fee)';

-- Doi khoa line-item: them shipping_seq (du lieu cu shipping_seq='' -> khoa van duy nhat nhu truoc).
ALTER TABLE cost_records
    DROP INDEX uk_cost_record_lineitem,
    ADD UNIQUE KEY uk_cost_record_lineitem
        (import_job_id, order_id, package_id, burger_sku, sup_sku, shipping_seq);
