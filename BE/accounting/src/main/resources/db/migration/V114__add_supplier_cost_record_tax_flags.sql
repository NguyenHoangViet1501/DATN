-- Hai cờ thuế của DÒNG REPORT, để tính lại giá vốn theo một ĐỢT GIÁ khác mà không cần file report
-- gốc: dựng lại dòng từ supplier_cost_records thì phải có đủ đầu vào mà công thức đã dùng.
--
-- NULL = dòng import TRƯỚC khi có 2 cột này → tầng tính lại coi như "không miễn IOSS" và "report có
-- thuế", và trả về số dòng phải đoán để người dùng biết.
ALTER TABLE supplier_cost_records
    ADD COLUMN ioss_exempt    BIT(1) NULL COMMENT 'Report có số IOSS → nhánh IOSS không thu VAT'
        AFTER accepted_date,
    ADD COLUMN report_has_tax BIT(1) NULL COMMENT 'Report ghi dòng này CÓ thuế (systemTax != 0)'
        AFTER ioss_exempt;
