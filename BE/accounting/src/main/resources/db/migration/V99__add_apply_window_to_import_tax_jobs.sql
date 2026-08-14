-- Lịch sử import thuế hiển thị "áp dụng từ … đến …" cho từng lần import (giống lịch sử bảng giá):
-- lưu luôn cửa sổ đã nhập vào job thay vì phải dò ngược qua các dòng thuế của batch.
ALTER TABLE import_tax_jobs
  ADD COLUMN apply_from DATETIME(6) NULL
    COMMENT 'Mốc bắt đầu hiệu lực của cửa sổ thuế nạp trong lần import này',
  ADD COLUMN apply_to DATETIME(6) NULL
    COMMENT 'Mốc kết thúc hiệu lực; NULL = vô thời hạn (hoặc job cũ chưa có khái niệm cửa sổ)';
