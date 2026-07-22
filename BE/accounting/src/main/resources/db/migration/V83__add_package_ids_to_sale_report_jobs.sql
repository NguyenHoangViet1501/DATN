-- Thêm hỗ trợ query Sale report theo Package IDs từ file Excel
ALTER TABLE sale_report_jobs
    MODIFY from_date DATE NULL,
    MODIFY to_date DATE NULL,
    ADD COLUMN query_type VARCHAR(16) NOT NULL DEFAULT 'DATE_RANGE' AFTER to_date,
    ADD COLUMN package_count INT NOT NULL DEFAULT 0 AFTER query_type;
