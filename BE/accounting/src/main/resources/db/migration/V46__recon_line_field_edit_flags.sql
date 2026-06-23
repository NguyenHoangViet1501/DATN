-- Cờ per-field cho dòng đối soát đã sửa tay (file sửa đối soát) — để FE hiện icon ✎ đúng cột
-- base/ship/tax/scan đã sửa, thay vì chỉ 1 cờ manually_edited cấp dòng. Mặc định 0 (chưa sửa).
ALTER TABLE order_reconciliation_line_results
    ADD COLUMN base_edited TINYINT(1) NOT NULL DEFAULT 0 AFTER manually_edited,
    ADD COLUMN ship_edited TINYINT(1) NOT NULL DEFAULT 0 AFTER base_edited,
    ADD COLUMN tax_edited  TINYINT(1) NOT NULL DEFAULT 0 AFTER ship_edited,
    ADD COLUMN scan_edited TINYINT(1) NOT NULL DEFAULT 0 AFTER tax_edited;
