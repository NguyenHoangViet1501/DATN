package com.leadsgen.accounting.dashboard;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;

/**
 * Ép kiểu & làm tròn cho các hàng {@code Object[]} trả về từ native query của dashboard. Native
 * query không có kiểu tĩnh: MySQL trả {@code COUNT} kiểu BIGINT, {@code SUM} kiểu DECIMAL, {@code
 * DATE()} kiểu {@link java.sql.Date} — gom hết về một chỗ để service không rải ép kiểu khắp nơi.
 *
 * <p>Mọi số tiền/% đều 2 số thập phân, {@link RoundingMode#HALF_UP} (§1.8).
 */
final class DashboardValues {

  /** Số chữ số thập phân cho tiền và phần trăm (§1.8). */
  static final int MONEY_SCALE = 2;

  static final BigDecimal ZERO = BigDecimal.ZERO.setScale(MONEY_SCALE, RoundingMode.HALF_UP);

  private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

  private DashboardValues() {}

  /** Ô số nguyên (COUNT/SUM CASE) → long; NULL → 0. */
  static long asLong(Object value) {
    return value == null ? 0L : ((Number) value).longValue();
  }

  /** Ô số tiền → BigDecimal 2 số thập phân; NULL → 0.00. */
  static BigDecimal asMoney(Object value) {
    if (value == null) {
      return ZERO;
    }
    BigDecimal raw =
        value instanceof BigDecimal decimal ? decimal : new BigDecimal(value.toString());
    return raw.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
  }

  /** Ô chuỗi → String hoặc null. */
  static String asText(Object value) {
    return value == null ? null : value.toString();
  }

  /** Ô ngày ({@link java.sql.Date} hoặc đã là {@link LocalDate}) → LocalDate; NULL → null. */
  static LocalDate asDate(Object value) {
    if (value instanceof LocalDate localDate) {
      return localDate;
    }
    if (value instanceof Date sqlDate) {
      return sqlDate.toLocalDate();
    }
    return null;
  }

  /** {@code part / whole × 100}, 2 số thập phân; {@code whole} = 0 → 0.00 (không chia cho 0). */
  static BigDecimal percentOf(BigDecimal part, BigDecimal whole) {
    if (whole == null || whole.signum() == 0 || part == null) {
      return ZERO;
    }
    return part.multiply(ONE_HUNDRED).divide(whole, MONEY_SCALE, RoundingMode.HALF_UP);
  }

  /** Như {@link #percentOf} nhưng cho số đếm. */
  static BigDecimal percentOf(long part, long whole) {
    return whole == 0 ? ZERO : percentOf(BigDecimal.valueOf(part), BigDecimal.valueOf(whole));
  }
}
