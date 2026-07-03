-- Đối soát giá vốn: lưu thêm PAYMENT_DATE từ file report (Sale report) để hiển thị + lọc theo ngày.
ALTER TABLE cost_records
    ADD COLUMN payment_date DATETIME NULL COMMENT 'Payment date tu file report (cot PAYMENT_DATE)';

-- Lọc theo payment_date của từng job → index phủ (import_job_id, payment_date).
CREATE INDEX idx_cost_records_job_payment ON cost_records (import_job_id, payment_date);
