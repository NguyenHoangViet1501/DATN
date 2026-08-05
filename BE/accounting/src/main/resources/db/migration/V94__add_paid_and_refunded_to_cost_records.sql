-- Package có mặt ở CẢ sheet invoice VÀ sheet refund của file xưởng = đã trả tiền rồi được hoàn lại.
-- Những package này KHÔNG cần đối soát nữa: 5 cột chênh lệch để 0, trạng thái MATCHED, ghi chú
-- "đã trả và refund".
--
-- Phải LƯU thành cột riêng (không suy lại từ số tiền hay từ ghi chú): mọi lần đối soát lại
-- (recomputeJob sau khi fill hoá đơn / thu hồi bổ sung) đều tính lại chênh lệch từ đầu, lúc đó không
-- còn thấy file xưởng nữa nên phải đọc cờ này mới biết bỏ đối soát; còn ghi chú thì kế toán sửa được
-- nên không dùng làm nguồn sự thật.
-- Cột lặp trên mọi dòng của package (giống các số theo package khác). Dòng cũ = 0 (vẫn đối soát).
ALTER TABLE cost_records
    ADD COLUMN paid_and_refunded TINYINT(1) NOT NULL DEFAULT 0
        COMMENT 'package co o ca sheet invoice va refund -> bo doi soat, chenh lech = 0';
