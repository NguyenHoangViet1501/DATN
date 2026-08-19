package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.dto.Tier6DiffPreviewResponse;
import com.leadsgen.accounting.pricing.dto.Tier6ImportResultResponse;

/** Cập nhật giá tier 6 lấy thẳng từ Oracle (thay thao tác export CSV rồi upload tay). */
public interface Tier6OracleService {

  /**
   * Xem trước: query Oracle rồi đối chiếu với giá đang lưu, trả số đếm 4 nhóm + chi tiết các dòng
   * đổi giá / thêm mới / SKU không khớp. KHÔNG ghi gì vào DB.
   *
   * @param shortcode lọc theo shortcode; null/rỗng = không lọc.
   * @param tag lọc theo tag xưởng; null/rỗng = tất cả xưởng.
   * @param cap số dòng chi tiết tối đa trả về.
   */
  Tier6DiffPreviewResponse preview(String shortcode, String tag, int cap);

  /** Áp giá thật: query lại Oracle rồi upsert bậc TIER_6/FACTORY. Chạy trong job nền. */
  Tier6ImportResultResponse apply(String shortcode, String tag);
}
