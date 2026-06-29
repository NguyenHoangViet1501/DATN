-- Đối soát doanh thu component-wise: lưu tổng report cấp order cho từng thành phần để so RIÊNG
-- base/ship/tax (không chỉ so tổng). Điều kiện MATCHED bổ sung: base_diff = ship_diff = tax_diff = 0
-- (diff = *_self − *_system). Cột nullable: đơn MISSING_PRICE / dữ liệu cũ để NULL.
ALTER TABLE order_reconciliation_results
    ADD COLUMN base_system DECIMAL(12, 2) NULL AFTER base_self,
    ADD COLUMN ship_system DECIMAL(12, 2) NULL AFTER ship_self,
    ADD COLUMN tax_system  DECIMAL(12, 2) NULL AFTER tax_self;
