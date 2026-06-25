-- Rule riêng cho seller tier6: base/buyer_paid tính theo giá tier0; tổng chênh T6→T0 (Σ (giá tier0 −
-- giá tier6) × qty) của order được lưu ở cấp order để đối soát "khớp = chênh đúng bằng cashback tier6"
-- và để trừ ra khỏi tổng lệch toàn report. NULL với order không phải tier6.
ALTER TABLE order_reconciliation_results
    ADD COLUMN tier_diff_t6_t0 DECIMAL(12, 2) NULL COMMENT 'Tong chenh T6->T0 (gia tier0 - gia tier6) * qty cua order tier6; NULL neu khong phai tier6';
