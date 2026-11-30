package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.dto.Tier6ImportResultResponse;

/** Import file giá tier 6 (chỉ nạp bậc TIER_6, nguồn FACTORY) — match variant theo SKU. */
public interface Tier6ImportService {

  /**
   * @param content nội dung file CSV (cột S_SKU + TIER_6_PRICE).
   * @return thống kê: tổng dòng, bỏ qua, số variant gán giá, SKU không khớp.
   */
  Tier6ImportResultResponse importTier6(byte[] content);
}
