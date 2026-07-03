-- Đối soát giá vốn: bổ sung cột tổng cho cost_records.
-- total_cms  = sup_cost (CMS) + sup_shipping_fee (CMS).
-- total_diff = total_cms − total_amount (tổng theo xưởng, đã có sẵn ở cột total_amount).
ALTER TABLE cost_records
    ADD COLUMN total_cms  DECIMAL(18, 4) NULL COMMENT 'Tong CMS = sup_cost + sup_shipping_fee',
    ADD COLUMN total_diff DECIMAL(18, 4) NULL COMMENT 'Chenh lech tong = total_cms - total_amount (xuong)';
