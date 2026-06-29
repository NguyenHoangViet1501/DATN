-- Cờ "đã sửa tay" cho snapshot đối soát từng dòng: kế toán xuất file đơn chưa khớp, sửa lại số tự
-- tính (base/ship/tax/scan) cho đúng rồi import lại → ghi đè dòng + đánh dấu đã sửa tay để phân biệt
-- với số hệ thống tự tính. Note (đã có sẵn) lưu lý do sửa.
ALTER TABLE order_reconciliation_line_results
    ADD COLUMN manually_edited BIT(1) NOT NULL DEFAULT b'0' AFTER priced;
