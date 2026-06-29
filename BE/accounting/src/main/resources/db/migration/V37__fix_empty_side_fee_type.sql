-- Sửa side fee có fee_type rỗng (do file kiểu Barnett: cột "Second side price" 1 cột không có tên
-- cột con → parser cũ lưu fee_type='') thành FRONT_BACK — khớp với khóa đối soát
-- (RevenueReconciliationService dùng SIDE_FEE_TYPE='FRONT_BACK' để cộng phí in mặt thứ 2) và để FE
-- hiện đúng tên cột. Đã kiểm: KHÔNG variant nào vừa có fee_type='' vừa có 'FRONT_BACK' cùng
-- price_source → không vi phạm uk_side_fee_variant_type_source khi update.
UPDATE variant_side_fees
SET fee_type = 'FRONT_BACK'
WHERE fee_type = '';
