-- Lưu cửa sổ hiệu lực (apply_from/apply_to) của LẦN import giá xưởng lên price_import_jobs để hiển thị
-- ở Lịch sử import (dễ biết bản nào áp ngày nào → chọn thu hồi đúng). Backfill job FACTORY cũ từ giá
-- đã ghi (mỗi batch = 1 window → MIN(apply_from), MAX(apply_to); window mở thì apply_to NULL).

ALTER TABLE price_import_jobs
    ADD COLUMN apply_from DATETIME(6) NULL COMMENT 'start window giá xưởng của lần import (FACTORY)',
    ADD COLUMN apply_to   DATETIME(6) NULL COMMENT 'end window (tùy chọn); NULL = vô thời hạn';

UPDATE price_import_jobs j
SET apply_from = (SELECT MIN(s.apply_from) FROM variant_price_sheets s
                  WHERE s.batch_id = j.id AND s.price_source = 'FACTORY'),
    apply_to = (SELECT MAX(s.apply_to) FROM variant_price_sheets s
                WHERE s.batch_id = j.id AND s.price_source = 'FACTORY')
WHERE j.price_source = 'FACTORY';
