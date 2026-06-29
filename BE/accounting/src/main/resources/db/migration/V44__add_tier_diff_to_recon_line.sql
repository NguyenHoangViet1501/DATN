-- Thêm cột tier_diff_t6_t0 lưu chênh lệch giữa giá bán của Tier 6 và Tier 0 (Starter) cho snapshot đối soát từng dòng.
ALTER TABLE order_reconciliation_line_results
    ADD COLUMN tier_diff_t6_t0 DECIMAL(12, 2) NULL COMMENT 'Chech lech giua gia variant cua Tier 6 va Tier 0 (Starter) nhan voi so luong';
