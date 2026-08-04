package com.leadsgen.accounting.costreport.domain;

import java.math.BigDecimal;

/**
 * Trạng thái đối soát giá vốn của 1 dòng, suy từ 3 chênh lệch base/ship/tổng. Lưu DB dạng tiếng Anh
 * (EnumType.STRING); FE map sang nhãn tiếng Việt khi hiển thị.
 */
public enum ReconStatus {
  /** Cả 3 chênh lệch đều trong dung sai → khớp. */
  MATCHED,
  /** Có ít nhất 1 chênh lệch vượt dung sai → lệch. */
  MISMATCH,
  /** Chưa áp file hóa đơn/xưởng (chưa có số xưởng để đối soát). */
  NO_INFO;

  /** Dung sai 0 — đồng bộ với FE (|diff| < 0.005 coi như khớp). */
  private static final BigDecimal TOLERANCE = new BigDecimal("0.005");

  /**
   * Suy trạng thái từ các chênh lệch (base/ship/label/tax/tổng): tất cả {@code null} (chưa áp file
   * xưởng) → {@link #NO_INFO}; mọi chênh lệch có giá trị đều trong dung sai → {@link #MATCHED}; còn
   * lại → {@link #MISMATCH}.
   */
  public static ReconStatus of(BigDecimal... diffs) {
    boolean allNull = true;
    boolean allWithinTolerance = true;
    for (BigDecimal diff : diffs) {
      if (diff != null) {
        allNull = false;
        if (diff.abs().compareTo(TOLERANCE) >= 0) {
          allWithinTolerance = false;
        }
      }
    }
    if (allNull) {
      return NO_INFO;
    }
    return allWithinTolerance ? MATCHED : MISMATCH;
  }
}
