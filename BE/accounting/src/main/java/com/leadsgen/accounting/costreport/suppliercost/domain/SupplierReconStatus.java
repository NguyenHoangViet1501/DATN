package com.leadsgen.accounting.costreport.suppliercost.domain;

import java.math.BigDecimal;

/**
 * Trạng thái đối soát giá vốn TỰ TÍNH của 1 package. Enum RIÊNG (không dùng chung với luồng cũ) vì
 * có thêm {@link #MISSING_PRICE}: package chứa dòng không tra được giá trả sup thì KHÔNG đối soát,
 * chứ không phải "lệch".
 */
public enum SupplierReconStatus {
  /** Mọi chênh lệch trong dung sai. */
  MATCHED,
  /** Có ít nhất 1 chênh lệch vượt dung sai. */
  MISMATCH,
  /** Chưa áp file invoice xưởng (chưa có số để so). */
  NO_INFO,
  /** Package có dòng thiếu giá trả sup (hoặc SKU không resolve được) → loại khỏi đối soát. */
  MISSING_PRICE;

  /** Dung sai 0.005 — giữ đúng ngưỡng của luồng đối soát giá vốn cũ. */
  private static final BigDecimal TOLERANCE = new BigDecimal("0.005");

  /**
   * Suy trạng thái từ các chênh lệch. Tất cả null (chưa áp file xưởng) → {@link #NO_INFO}; mọi
   * chênh lệch trong dung sai → {@link #MATCHED}; còn lại → {@link #MISMATCH}. Package thiếu giá
   * KHÔNG đi qua đây — caller gán thẳng {@link #MISSING_PRICE}.
   */
  public static SupplierReconStatus of(BigDecimal... diffs) {
    boolean allNull = true;
    boolean withinTolerance = true;
    for (BigDecimal diff : diffs) {
      if (diff != null) {
        allNull = false;
        if (diff.abs().compareTo(TOLERANCE) >= 0) {
          withinTolerance = false;
        }
      }
    }
    if (allNull) {
      return NO_INFO;
    }
    return withinTolerance ? MATCHED : MISMATCH;
  }
}
