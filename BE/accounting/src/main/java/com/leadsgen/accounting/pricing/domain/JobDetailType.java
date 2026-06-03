package com.leadsgen.accounting.pricing.domain;

/** Loại mục chi tiết trong 1 job import. */
public enum JobDetailType {
  /** Tạo mới product (shortcode chưa tồn tại). */
  CREATED_PRODUCT,
  /** Tạo mới variant orphan (màu cụ thể chưa có ở location nào của tag). */
  CREATED_VARIANT,
  /** Dòng bị bỏ qua (All color không khớp variant nào). */
  SKIPPED
}
