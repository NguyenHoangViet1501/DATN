package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.dto.Tier6ImportResultResponse;
import java.math.BigDecimal;
import java.util.Map;

/** Import file giá tier 6 (chỉ nạp bậc TIER_6, nguồn FACTORY) — match variant theo SKU. */
public interface Tier6ImportService {

  /**
   * @param content nội dung file CSV (cột S_SKU + TIER_6_PRICE).
   * @return thống kê: tổng dòng, bỏ qua, số variant gán giá, SKU không khớp.
   */
  Tier6ImportResultResponse importTier6(byte[] content);

  /**
   * Ghi giá tier 6 từ bảng giá đã gom sẵn theo SKU (nguồn Oracle dùng chung đường ghi với file):
   * upsert bậc TIER_6/FACTORY cho MỌI variant khớp SKU, không đụng tier khác.
   *
   * @param priceBySku giá tier 6 theo SKU (đã gom trùng + làm tròn).
   * @param rowsTotal tổng dòng nguồn đọc được — chỉ để thống kê.
   * @param rowsSkipped số dòng nguồn bỏ qua — chỉ để thống kê.
   */
  Tier6ImportResultResponse applyPrices(
      Map<String, BigDecimal> priceBySku, int rowsTotal, int rowsSkipped);
}
