-- Cờ Seller tier đã sửa tay (import file sửa đối soát, đổi cột Seller tier) → FE hiện icon bút chì.
ALTER TABLE order_reconciliation_results
    ADD COLUMN tier_edited TINYINT(1) NOT NULL DEFAULT 0 COMMENT 'seller_tier đã sửa tay';
