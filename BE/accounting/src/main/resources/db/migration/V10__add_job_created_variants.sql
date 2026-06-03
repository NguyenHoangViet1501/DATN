-- Lưu danh sách variant orphan được tạo trong job (mô tả shortcode/size/color/location/sku), nối
-- bằng newline. Bổ sung cạnh skipped_reasons để client xem chi tiết qua GET /price-imports/{id}.
ALTER TABLE price_import_jobs
    ADD COLUMN created_variants VARCHAR(4000) NULL AFTER skipped_reasons;
