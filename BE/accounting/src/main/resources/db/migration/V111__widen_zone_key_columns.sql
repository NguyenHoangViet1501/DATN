-- Nới cột zone key từ VARCHAR(64) → VARCHAR(255).
--
-- VÌ SAO: zone nhóm country có key là "C_" + các mã ISO-2 đã sort, nối bằng "_" (vd C_AT_IT_NL).
-- Bảng giá Champy khai MỘT cột ship cho 31 nước EU nên key dài 94 ký tự, vượt 64 → import chết
-- giữa đường với "Data truncation: Data too long for column 'zone_key'" (job 2efd61ea thất bại).
-- 64 ký tự chỉ chứa được nhóm ~21 nước; 255 chứa được ~84 nước, đủ xa cho mọi cách gộp thực tế.
--
-- 3 cột phải nới CÙNG LÚC vì chúng tham chiếu nhau bằng chính chuỗi key:
--   shipping_zone_members.zone_key  ← membership (mã nước → zone)
--   supplier_shipping_prices.zone   ← giá ship trả sup
--   variant_shipping_prices.zone    ← giá ship bên bán (cùng quy ước key, cùng rủi ro)
-- Nới thiếu một cột thì lỗi chỉ dịch sang bảng khác.
--
-- KHÔNG đụng sale_report_records.zone: cột đó của report, hiện NULL toàn bộ, không phải zone key.
--
-- An toàn: chỉ MỞ RỘNG kiểu (không mất dữ liệu, không đổi tên/xoá cột). Cột `zone` nằm trong unique
-- index uk_shipping_active / uk_sup_shipping_active — sau khi nới, key index dài nhất ≈ 1.5KB, vẫn
-- dưới hạn 3072 byte của InnoDB nên index rebuild được (đã thử trên bảng clone).
ALTER TABLE shipping_zone_members
    MODIFY COLUMN zone_key VARCHAR(255) NOT NULL COMMENT 'US|US_STATE|WW|C_<codes>';

ALTER TABLE supplier_shipping_prices
    MODIFY COLUMN zone VARCHAR(255) NOT NULL COMMENT 'US|US_STATE|WW|C_<codes>';

ALTER TABLE variant_shipping_prices
    MODIFY COLUMN zone VARCHAR(255) NOT NULL COMMENT 'zone key dung theo file: US|US_STATE|WW|C_<codes> (nhom country)';
