package com.leadsgen.accounting.pricing.domain;

/**
 * Bậc giá bán (Standard Price). Thứ tự = index tier: Starter(0) → Diamond(5) → Tier 6(6). TIER_6 là
 * bậc cao thêm (cashback tier 6): đối soát định giá bằng giá Starter + phụ phí, giá TIER_6 còn trong
 * DB là dữ liệu cũ (chức năng nạp file tier 6 đã bỏ). KHÔNG có trong file giá xưởng "Giá bán".
 */
public enum TierCode {
  STARTER,
  BRONZE,
  SILVER,
  GOLD,
  PLATINUM,
  DIAMOND,
  TIER_6
}
