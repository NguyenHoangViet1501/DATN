-- Gộp tag 'Rocky UK' → 'Rocky'. Print Logistics UK (xMpfnrJBLiHCZMCG) gộp về cùng tag với
-- Print Logistics (e8LG0eYy3LkbDWsy) — cùng facility UK. Sau gộp, tag 'Rocky' map 2 location
-- (hợp lệ: 1 tag → nhiều location, vd Matterhorn = {TSC, TSC TTS}).
-- KHÔNG drop/rename cột (handbook §1.11, expand-and-contract). Idempotent: chạy lại không đổi kết quả.

-- 1) Master location: đưa tag cũ về tag mới (locations khoá PK theo id, không unique theo tag → an toàn).
UPDATE locations SET tag = 'Rocky' WHERE tag = 'Rocky UK';

-- 2) Dọn membership zone tồn dư của tag cũ (nếu file 'Rocky UK' từng được import).
--    Bộ zone của 'Rocky' được parser ghi đè ở lần import kế (delete-then-insert theo tag/price_source),
--    nên xoá thẳng dòng tag cũ là an toàn và tránh đụng unique key (tag, member_code, price_source).
DELETE FROM shipping_zone_members WHERE tag = 'Rocky UK';
