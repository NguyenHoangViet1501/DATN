package com.leadsgen.accounting.pricing.calc;

/** Phân loại 1 dòng khi đối chiếu giá tier 6 Oracle với giá đang lưu trong hệ thống. */
public enum Tier6DiffAction {

  /** Variant đã có giá tier 6 nhưng khác giá Oracle → sẽ ghi đè. */
  CHANGED,

  /** Variant chưa có giá tier 6 nào → sẽ tạo mới. */
  ADDED,

  /** Variant đã có giá tier 6 đúng bằng giá Oracle → không đụng tới. */
  UNCHANGED,

  /** SKU Oracle trả về nhưng hệ thống chưa có variant nào khớp → không ghi được. */
  SKU_NOT_FOUND
}
