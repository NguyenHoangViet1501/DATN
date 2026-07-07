-- Tách phụ phí tax (Spire +$3 / Helia +$3.5, từ 1/7) khỏi VAT để FE hiện 3 cột: VAT tính · Phụ phí ·
-- Tổng tax tính. tax_self (đã có) = tổng; cột này = phần phụ phí; VAT tính = tax_self − tax_surcharge_self.
ALTER TABLE order_reconciliation_line_results
    ADD COLUMN tax_surcharge_self DECIMAL(12, 2) NULL AFTER tax_self;
