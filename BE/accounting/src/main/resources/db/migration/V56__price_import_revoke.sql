-- Thu hồi (revoke) 1 lần import giá xưởng: soft-delete toàn bộ dòng giá của batch (= price_import_jobs.id).
-- price_import_jobs lưu thêm: price_source (để biết job là FACTORY/PROMOTION, FE chỉ cho thu hồi FACTORY)
-- và revoked_at (mốc thu hồi; NULL = chưa thu hồi). KHÔNG xoá cứng dòng giá — chỉ active=0, giữ lịch sử.

ALTER TABLE price_import_jobs
    ADD COLUMN price_source VARCHAR(16) NULL COMMENT 'FACTORY|PROMOTION — nguồn giá của lần import',
    ADD COLUMN revoked_at   DATETIME(6) NULL COMMENT 'mốc thu hồi (active=0 toàn bộ giá của batch); NULL=chưa';

-- Backfill price_source cho job cũ theo dòng giá đã ghi (kể cả active=0). PROMOTION ưu tiên nhận diện
-- trước, phần còn lại có dòng FACTORY → FACTORY. Job không còn dòng nào (failed/skipped) để NULL.
UPDATE price_import_jobs j
SET price_source = 'PROMOTION'
WHERE price_source IS NULL
  AND EXISTS (SELECT 1 FROM variant_price_sheets s
              WHERE s.batch_id = j.id AND s.price_source = 'PROMOTION');

UPDATE price_import_jobs j
SET price_source = 'FACTORY'
WHERE price_source IS NULL
  AND EXISTS (SELECT 1 FROM variant_price_sheets s
              WHERE s.batch_id = j.id AND s.price_source = 'FACTORY');
