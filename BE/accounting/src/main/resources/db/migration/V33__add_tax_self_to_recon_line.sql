-- Tax tu tinh PER-LINE (EU/IOSS = rate*(base+ship)) cho snapshot tung dong. Da gom trong line_total
-- (= base + ship + tax) de cot "Tong (tinh)" khop "Tong (report)" = seller_paid.
ALTER TABLE order_reconciliation_line_results
  ADD COLUMN tax_self DECIMAL(12, 2) NULL COMMENT 'Thue tu tinh dong (EU/IOSS = rate*(base+ship)); da gom trong line_total';
