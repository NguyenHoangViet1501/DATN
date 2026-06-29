-- Cột DISCOUNT từ file Sale report: lưu theo từng dòng (line-item). Tổng discount của order được trừ
-- vào "buyer paid tính" để ra số cuối cùng. Snapshot order lưu tổng discount cấp order để hiển thị.
ALTER TABLE sale_report_records
    ADD COLUMN discount DECIMAL(18, 4) NULL COMMENT 'Giam gia theo dong (cot DISCOUNT cua report)';

ALTER TABLE order_reconciliation_results
    ADD COLUMN discount DECIMAL(12, 2) NULL COMMENT 'Tong discount cua order (da tru vao buyer_paid_self)';
