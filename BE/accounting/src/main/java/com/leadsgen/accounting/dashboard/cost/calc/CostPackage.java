package com.leadsgen.accounting.dashboard.cost.calc;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 1 kiện hàng đã gộp (mỗi kiện 1 bản, của kỳ mới nhất). Số tiền có thể null: {@code selfTotal} null
 * = thiếu giá, {@code workshopTotal} null = chưa có hoá đơn xưởng, diff null = chưa so được.
 *
 * <p>Diff = tự tính − xưởng: ÂM nghĩa là xưởng tính THỪA.
 */
public record CostPackage(
    String packageId,
    String orderId,
    String sellerId,
    String workshop,
    String invoiceNo,
    LocalDate paymentDate,
    String status,
    BigDecimal selfTotal,
    BigDecimal workshopTotal,
    BigDecimal baseDiff,
    BigDecimal shipDiff,
    BigDecimal labelDiff,
    BigDecimal taxDiff,
    BigDecimal totalDiff,
    BigDecimal refund) {

  public static final String MATCHED = "MATCHED";
  public static final String MISMATCH = "MISMATCH";
  public static final String NO_INFO = "NO_INFO";
  public static final String MISSING_PRICE = "MISSING_PRICE";

  /** Tên hiển thị khi kiện không gắn tag xưởng. */
  public static final String UNKNOWN_WORKSHOP = "(Chưa rõ xưởng)";

  public String workshopOrUnknown() {
    return workshop == null || workshop.isBlank() ? UNKNOWN_WORKSHOP : workshop;
  }
}
