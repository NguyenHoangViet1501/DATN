-- Cửa sổ hiệu lực khuyến mãi (đọc từ note "Apply from <từ> to <đến>" trong file CTKM). Đối soát:
-- với variant có KM + có cửa sổ này, chỉ áp giá KM khi D_ACCEPTED của đơn nằm trong [apply_from,
-- apply_to]; ngoài khoảng → dùng giá xưởng. Chỉ apply_from (apply_to NULL) = từ ngày đó trở đi.
-- NULL cả hai = KM không giới hạn ngày (áp như cũ). Lưu trên header giá (1 cửa sổ / variant / nguồn).
ALTER TABLE variant_price_sheets
    ADD COLUMN apply_from DATE NULL,
    ADD COLUMN apply_to   DATE NULL;
