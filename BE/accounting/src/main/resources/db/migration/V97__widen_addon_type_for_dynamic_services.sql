-- Addon chuyển sang long-format (key suy động từ nhãn cột file giá, giống variant_side_fees.fee_type)
-- nên nới addon_type cho bằng fee_type VARCHAR(64): xưởng bật dịch vụ mới không phải sửa schema.
-- CHỈ nới rộng, không đổi nghĩa/không đổi dữ liệu → zero-downtime, tương thích ngược hoàn toàn.
ALTER TABLE variant_addon_fees
  MODIFY addon_type VARCHAR(64) NOT NULL
  COMMENT 'Key dịch vụ thêm, long-format suy từ nhãn cột file giá (PRIORITY, ORDER_WITH_LABEL, PROACTIVE_TRACKING, DESIGN_FEE, PACKING_SLIP, STICKER_2X2, ON_DEMAND_INSERT_PACK, ...)';
