-- Lưu PHIÊN BẢN GIÁ đã dùng khi đối soát từng dòng: batch_id (= price_import_jobs.id) của giá xưởng
-- và giá khuyến mãi tại thời điểm tính. Sau này nhìn lại biết "lúc đối soát đã tính với giá cũ nào",
-- truy ngược về file/thời điểm/nguồn import qua price_import_jobs. NULL nếu dòng thiếu giá hoặc
-- variant không có nguồn tương ứng (vd không có KM → promotion_batch_id NULL).
ALTER TABLE order_reconciliation_line_results
    ADD COLUMN factory_batch_id   BINARY(16) NULL AFTER priced,
    ADD COLUMN promotion_batch_id BINARY(16) NULL AFTER factory_batch_id;
