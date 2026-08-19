-- Discount tới nay chỉ là số ĐỌC VÀO từ report (sale_report_records.discount) rồi chảy thẳng vào
-- công thức, nên chưa bao giờ được snapshot ở cấp dòng đối soát. Nay kế toán được sửa discount trên
-- file "đơn chưa khớp" → cần chỗ lưu số đã sửa, theo đúng khuôn của base/ship/tax/scan
-- (<cột>_self + <cột>_edited) để carryEdits đắp lại được sau mỗi lần tính lại.
--
-- CỐ Ý KHÔNG ghi đè sale_report_records.discount: đó là dữ liệu GỐC của report, phải giữ để cột
-- "Discount" trên file xuất còn nói đúng report ghi gì và để import lại/đối soát lại không lệch.
ALTER TABLE order_reconciliation_line_results
  ADD COLUMN discount_self DECIMAL(12, 2) NULL
    COMMENT 'Discount áp cho dòng: NULL = dùng số gốc của report; có giá trị = kế toán đã sửa tay',
  ADD COLUMN discount_edited TINYINT(1) NOT NULL DEFAULT 0
    COMMENT 'Đánh dấu ô discount của dòng này đã bị sửa tay (giữ lại khi tính lại đơn)';
