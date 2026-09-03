-- Đối soát giá vốn tự tính — bổ sung 3 cột để có ĐỦ rule như luồng cũ:
--   * paid_and_refunded : package có ở CẢ sheet invoice VÀ sheet refund của file xưởng → đã trả rồi
--     được hoàn, KHÔNG đối soát nữa (5 chênh lệch = 0, trạng thái MATCHED).
--   * refund_total_amount: tổng "Total amount" các dòng ở sheet REFUND; tách riêng vì package
--     "đã trả và refund" mang số của sheet INVOICE ở total_amount, không có cột này là mất số hoàn.
--   * note: ghi chú theo package — hệ thống tự ghi "refund" / "đã trả và refund", kế toán sửa được.
-- Giá trị theo package nên LẶP trên mọi dòng của package, giống các cột package khác.
ALTER TABLE supplier_cost_records
    ADD COLUMN paid_and_refunded    BIT(1)         NOT NULL DEFAULT b'0'
        COMMENT 'có ở cả sheet invoice và sheet refund → không đối soát',
    ADD COLUMN refund_total_amount  DECIMAL(18,4)  NULL
        COMMENT 'tổng Total amount ở sheet REFUND của file xưởng',
    ADD COLUMN note                 VARCHAR(1000)  NULL
        COMMENT 'ghi chú theo package (hệ thống tự ghi refund/đã trả và refund; kế toán sửa được)';
