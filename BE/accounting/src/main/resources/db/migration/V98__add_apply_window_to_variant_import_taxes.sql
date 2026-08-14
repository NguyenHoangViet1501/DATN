-- Thuế nhập khẩu có HIỆU LỰC THEO NGÀY giống bảng giá xưởng: mỗi lần import là 1 CỬA SỔ
-- [apply_from, apply_to] cho cùng (variant, calc_type). Đối soát chọn cửa sổ theo payment_date của
-- dòng (PriceWindowResolver), thay vì luôn lấy bản đang hoạt động duy nhất.
ALTER TABLE variant_import_taxes
  ADD COLUMN apply_from DATETIME(6) NULL
    COMMENT 'Ngày bắt đầu hiệu lực của cửa sổ thuế (bao gồm mốc này)',
  ADD COLUMN apply_to DATETIME(6) NULL
    COMMENT 'Ngày kết thúc hiệu lực (bao gồm mốc này); NULL = cửa sổ mở, chưa có ngày hết';

-- Dữ liệu cũ chưa có mốc → gán về ngày thuế nhập khẩu bắt đầu áp (1/7/2026) để thành cửa sổ NỀN:
-- đơn trước mốc này vẫn dùng được (resolver rơi về cửa sổ apply_from nhỏ nhất khi không khớp).
UPDATE variant_import_taxes SET apply_from = '2026-07-01 00:00:00' WHERE apply_from IS NULL;

ALTER TABLE variant_import_taxes
  MODIFY apply_from DATETIME(6) NOT NULL
    COMMENT 'Ngày bắt đầu hiệu lực của cửa sổ thuế (bao gồm mốc này)';

-- Khoá duy nhất chuyển từ (variant, calc_type) sang (variant, calc_type, apply_from): 1 variant được
-- phép có NHIỀU cửa sổ, nhưng mỗi cửa sổ chỉ 1 bản ghi (re-import cùng ngày = ghi đè đúng cửa sổ đó).
ALTER TABLE variant_import_taxes
  DROP INDEX uq_variant_import_tax_type,
  ADD UNIQUE KEY uq_variant_import_tax_window (variant_id, calc_type, apply_from);
