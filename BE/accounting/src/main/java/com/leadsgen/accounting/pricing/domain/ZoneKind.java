package com.leadsgen.accounting.pricing.domain;

/**
 * Loại thành viên zone — chỉ những loại có liệt kê mã thành viên mới lưu vào
 * {@code shipping_zone_members}. US (đất liền) và WW (catch-all) là fallback ở resolver, không lưu
 * row membership.
 */
public enum ZoneKind {
  /** Mã bang/territory US (state_code, vd AK). */
  US_STATE,
  /** Mã quốc gia (country code, vd NL). */
  COUNTRY
}
