-- Lưu RIÊNG phần phí in (FRONT_BACK + SLEEVE) của mỗi dòng để FE tách hiển thị "Base (tính)" thuần
-- và "Phí in (tính)". base_self GIỮ NGUYÊN nghĩa = TỔNG base (base thuần + phí in) nên đối soát/diff
-- không đổi. Nullable: dòng đối soát cũ (trước migration) chưa có → FE coi như 0 (base thuần = tổng).
ALTER TABLE order_reconciliation_line_results
    ADD COLUMN print_self DECIMAL(12,2) NULL AFTER base_self;
