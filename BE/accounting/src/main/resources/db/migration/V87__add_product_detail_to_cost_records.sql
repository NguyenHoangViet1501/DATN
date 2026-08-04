-- Bảng đối soát giá vốn hiển thị thêm 5 cột lấy nguyên từ Sale report để kế toán đối chiếu số lượng
-- và số mặt in của từng line-item: Quantity, Side, Front, Back, Other Sides (định dạng cũ:
-- QUANTITY, SIDE, FRONT, BACK, OTHER_SIDES).
-- CHỈ để xem/xuất file — KHÔNG tham gia bất kỳ phép tính đối soát nào (chênh lệch, trạng thái).
-- Dòng đã import trước khi có cột này để NULL; import lại (bổ sung file report) vào cùng job sẽ
-- upsert theo khóa nghiệp vụ và fill các cột này, không mất dữ liệu xưởng đã áp.
ALTER TABLE cost_records
    ADD COLUMN quantity    INT NULL
        COMMENT 'Cot Quantity / QUANTITY cua file report (chi hien thi)' AFTER sup_sku,
    ADD COLUMN side        INT NULL
        COMMENT 'Cot Side / SIDE cua file report (chi hien thi)' AFTER quantity,
    ADD COLUMN front       INT NULL
        COMMENT 'Cot Front / FRONT cua file report (chi hien thi)' AFTER side,
    ADD COLUMN back        INT NULL
        COMMENT 'Cot Back / BACK cua file report (chi hien thi)' AFTER front,
    ADD COLUMN other_sides INT NULL
        COMMENT 'Cot Other Sides / OTHER_SIDES cua file report (chi hien thi)' AFTER back;
