package com.leadsgen.accounting.pricing.domain;

/**
 * Bậc giá bán (Standard Price). Thứ tự = index tier: Starter(0) → Diamond(5) → Tier 6(6). TIER_6 là
 * bậc cao thêm (cashback tier 6), nạp riêng qua file tier 6 — KHÔNG có trong file giá xưởng "Giá bán"
 * (parser cũ chỉ map Starter→Diamond).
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
