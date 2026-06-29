-- Tax tu tinh (B1 mo rong): EU/IOSS = rate * (base + ship). Cong vao self_total de doi soat voi
-- seller_paid (= base + ship + tax). Don non-EU/khong co thue suat -> 0. NULL khi MISSING_PRICE.
ALTER TABLE order_reconciliation_results
  ADD COLUMN tax_self DECIMAL(12, 2) NULL COMMENT 'Thue tu tinh (EU/IOSS = rate*(base+ship)); cong vao self_total';
