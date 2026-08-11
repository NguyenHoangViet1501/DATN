-- Tiền HOÀN của package theo file xưởng = tổng cột "Total amount" của các dòng ở sheet REFUND.
--
-- Trước đây số này bị MẤT với package có mặt ở CẢ sheet invoice VÀ sheet refund ("đã trả và refund"):
-- parser chỉ giữ số bên sheet invoice (số phải trả) và gắn cờ paid_and_refunded, còn số hoàn thì bỏ đi
-- nên tab "Tổng hợp invoice" không có gì để trừ. Với package CHỈ có ở sheet refund thì số hoàn nằm ở
-- total_amount, nhưng vẫn ghi thêm vào cột này để mọi package có tiền hoàn đều đọc CÙNG một chỗ.
--
-- NULL = package không có dòng nào ở sheet refund (khác 0 = có dòng refund nhưng tổng bằng 0).
-- Cột lặp trên mọi dòng của package, giống các số xưởng khác. Dòng cũ = NULL: kỳ đã import trước bản
-- này phải áp lại file xưởng ("Import bổ sung (xưởng)") mới có số hoàn.
ALTER TABLE cost_records
    ADD COLUMN refund_total_amount DECIMAL(18, 4) NULL
        COMMENT 'tong Total amount ben sheet refund cua file xuong; NULL = khong co dong refund';
