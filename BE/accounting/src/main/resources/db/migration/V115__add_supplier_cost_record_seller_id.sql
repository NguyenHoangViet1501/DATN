-- Mã seller của đơn, cùng mục đích với 2 cờ thuế ở V114: tính lại giá vốn theo một ĐỢT GIÁ khác
-- phải dựng lại dòng từ supplier_cost_records, mà nhánh MIỄN VAT so theo mã seller.
--
-- Tách khỏi V114 vì V114 đã được apply ở môi trường dev trước khi cột này ra đời (sửa file cũ sẽ
-- lệch checksum). NULL = dòng import trước khi có cột → coi như seller không được miễn VAT.
ALTER TABLE supplier_cost_records
    ADD COLUMN seller_id VARCHAR(64) NULL COMMENT 'Mã seller của đơn — để biết seller miễn VAT'
        AFTER report_has_tax;
