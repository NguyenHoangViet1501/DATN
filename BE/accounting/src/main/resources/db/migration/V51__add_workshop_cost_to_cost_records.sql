-- Đối soát giá vốn: bổ sung dữ liệu XƯỞNG trả về (file template) vào cùng bảng cost_records.
-- Cột từ report (sup_cost, sup_shipping_fee) là số CMS; các cột dưới là số xưởng + chênh lệch.
-- Khớp theo PackageID (xem applyWorkshopCosts). Trước mắt lấy: base cost, shipping fee, total amount,
-- partner, invoice no.
ALTER TABLE cost_records
    ADD COLUMN partner       VARCHAR(128)   NULL COMMENT 'Partner (xuong) tu file template',
    ADD COLUMN base_cost     DECIMAL(18, 4) NULL COMMENT 'Base cost xuong tra ve (file template)',
    ADD COLUMN shipping_fee  DECIMAL(18, 4) NULL COMMENT 'Shipping fee xuong tra ve (file template)',
    ADD COLUMN total_amount  DECIMAL(18, 4) NULL COMMENT 'Total amount xuong (file template)',
    ADD COLUMN invoice_no    VARCHAR(128)   NULL COMMENT 'Invoice no. xuong (file template)',
    ADD COLUMN base_diff     DECIMAL(18, 4) NULL COMMENT 'Chenh lech base = sup_cost (CMS) - base_cost (xuong)',
    ADD COLUMN ship_diff     DECIMAL(18, 4) NULL COMMENT 'Chenh lech ship = sup_shipping_fee (CMS) - shipping_fee (xuong)';
