-- Phí ship CHỈ được đối soát khi partner là bên trả phí ship. File report cho biết điều này qua cột
-- "Shipping Paid By" (định dạng mới) hoặc S_SHIPPING_PAID_BY (định dạng cũ):
--   * mới: chỉ giá trị PARTNER mới tính phí ship;
--   * cũ : tính phí ship TRỪ KHI giá trị thuộc {SELLER, GORI, EASYPOST}.
-- Lưu cả giá trị thô (để kế toán soi ai trả ship) lẫn cờ đã quy ra (để recomputePackages/áp file
-- xưởng không phải suy lại luật theo từng định dạng file).
-- Dòng cũ import trước khi có cột này: count_shipping_fee = TRUE để GIỮ NGUYÊN kết quả đối soát đã có.
ALTER TABLE cost_records
    ADD COLUMN shipping_paid_by   VARCHAR(32) NULL
        COMMENT 'Gia tri tho cot Shipping Paid By / S_SHIPPING_PAID_BY cua file report' AFTER shipping_method,
    ADD COLUMN count_shipping_fee TINYINT(1) NOT NULL DEFAULT 1
        COMMENT '1 = tinh phi ship vao doi soat (partner tra ship); 0 = bo qua phi ship' AFTER shipping_paid_by;
