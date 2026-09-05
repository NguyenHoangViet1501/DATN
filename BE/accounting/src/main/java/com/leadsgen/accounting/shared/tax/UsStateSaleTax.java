package com.leadsgen.accounting.shared.tax;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Sale tax của Mỹ theo BANG cho xưởng RVPrint (tag {@code Emory}): chỉ 3 bang có thuế, tính trên
 * {@code base + ship}.
 *
 * <pre>
 *   HI 4.5%   ·   MD 6%   ·   NY 8.54%
 * </pre>
 *
 * <p>Thay cho luật cũ đọc thuế suất từ cột {@code S_PARTNER_TAX_SNAPSHOT} của report: bảng suất
 * chốt theo nghiệp vụ nên hai luồng — đối soát DOANH THU và giá vốn TỰ TÍNH — dùng chung một nguồn,
 * không thể lệch nhau. Đổi suất thì sửa đúng một chỗ này.
 *
 * <p>Cố ý KHÔNG trừ discount khỏi base thuế (khác VAT của EU/UK): nghiệp vụ chốt công thức là
 * {@code rate × (base + ship)}.
 */
public final class UsStateSaleTax {

  /** Bang → thuế suất (dạng phân số). Bang không có trong bảng = không thu sale tax. */
  private static final Map<String, BigDecimal> RATE_BY_STATE =
      Map.of(
          "HI", new BigDecimal("0.045"),
          "MD", new BigDecimal("0.06"),
          "NY", new BigDecimal("0.0854"));

  /** Các cách report ghi nước Mỹ. */
  private static final Set<String> US_COUNTRY = Set.of("US", "USA", "UNITED STATES");

  private UsStateSaleTax() {}

  /**
   * Thuế suất của dòng; {@code null} = không thu (đơn ngoài US, thiếu bang, hoặc bang không nằm
   * trong 3 bang có thuế).
   *
   * @param country tên/mã nước nhận của đơn
   * @param addState mã bang nhận (vd {@code NY})
   */
  public static BigDecimal rateOf(String country, String addState) {
    if (country == null || addState == null) {
      return null;
    }
    if (!US_COUNTRY.contains(country.trim().toUpperCase(Locale.ROOT))) {
      return null;
    }
    return RATE_BY_STATE.get(addState.trim().toUpperCase(Locale.ROOT));
  }

  /**
   * Tiền sale tax = {@code rate × (base + ship)}, làm tròn 2 số như report; {@code null} khi dòng
   * không thuộc bang có thuế.
   */
  public static BigDecimal taxOf(
      String country, String addState, BigDecimal base, BigDecimal ship) {
    BigDecimal rate = rateOf(country, addState);
    if (rate == null) {
      return null;
    }
    return rate.multiply(nz(base).add(nz(ship))).setScale(2, java.math.RoundingMode.HALF_UP);
  }

  private static BigDecimal nz(BigDecimal value) {
    return value == null ? BigDecimal.ZERO : value;
  }
}
