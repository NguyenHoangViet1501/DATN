package com.leadsgen.accounting.dashboard.cost.calc;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Tiền và phần trăm: 2 chữ số thập phân, HALF_UP (§1.8). */
final class Money {

  static final int SCALE = 2;
  private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

  private Money() {}

  static BigDecimal of(BigDecimal v) {
    return (v == null ? BigDecimal.ZERO : v).setScale(SCALE, RoundingMode.HALF_UP);
  }

  static BigDecimal nz(BigDecimal v) {
    return v == null ? BigDecimal.ZERO : v;
  }

  /** part / whole × 100; whole = 0 → 0. */
  static BigDecimal pct(BigDecimal part, BigDecimal whole) {
    if (whole == null || whole.signum() == 0) {
      return of(BigDecimal.ZERO);
    }
    return part.multiply(HUNDRED).divide(whole, SCALE, RoundingMode.HALF_UP);
  }

  static BigDecimal pct(long part, long whole) {
    return pct(BigDecimal.valueOf(part), BigDecimal.valueOf(whole));
  }

  /** (hiện tại − trước) / trước × 100; kỳ trước = 0 → null (không so được). */
  static BigDecimal change(BigDecimal current, BigDecimal previous) {
    if (previous == null || previous.signum() == 0) {
      return null;
    }
    return current
        .subtract(previous)
        .multiply(HUNDRED)
        .divide(previous.abs(), SCALE, RoundingMode.HALF_UP);
  }

  /** Phần xưởng tính THỪA của 1 chênh lệch (diff âm → |diff|), còn lại 0. */
  static BigDecimal over(BigDecimal diff) {
    return diff != null && diff.signum() < 0 ? diff.negate() : BigDecimal.ZERO;
  }

  /** Phần xưởng tính THIẾU của 1 chênh lệch (diff dương), còn lại 0. */
  static BigDecimal under(BigDecimal diff) {
    return diff != null && diff.signum() > 0 ? diff : BigDecimal.ZERO;
  }
}
