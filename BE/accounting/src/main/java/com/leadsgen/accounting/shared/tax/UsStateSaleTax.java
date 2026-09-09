package com.leadsgen.accounting.shared.tax;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Sale tax của Mỹ theo BANG, khai theo TỪNG XƯỞNG — tính trên {@code base + ship}.
 *
 * <pre>
 *   RVPrint  (tag Emory)   : HI 4.5%  ·  MD 6%  ·  NY 8.54%
 *   CustomCat(tag Barnett) : HI 4.5%
 * </pre>
 *
 * <p>Khai theo xưởng chứ không dùng một bảng chung: hai xưởng cùng bang HI có thể khác suất, và
 * xưởng không có tên ở đây thì KHÔNG thu đồng nào — thêm xưởng mới là thêm một dòng trong bảng.
 *
 * <p>Thay cho luật cũ đọc thuế suất từ cột {@code S_PARTNER_TAX_SNAPSHOT} của report: bảng suất
 * chốt theo nghiệp vụ nên hai luồng — đối soát DOANH THU và giá vốn TỰ TÍNH — dùng chung một nguồn,
 * không thể lệch nhau. Đổi suất thì sửa đúng một chỗ này.
 *
 * <p>Cố ý KHÔNG trừ discount khỏi base thuế (khác VAT của EU/UK): nghiệp vụ chốt công thức là
 * {@code rate × (base + ship)}.
 */
public final class UsStateSaleTax {

  /** Suất của RVPrint — xưởng duy nhất thu cả 3 bang. */
  private static final Map<String, BigDecimal> EMORY_RATES =
      Map.of(
          "HI", new BigDecimal("0.045"),
          "MD", new BigDecimal("0.06"),
          "NY", new BigDecimal("0.0854"));

  /** CustomCat chỉ thu ở Hawaii, cùng suất với RVPrint. */
  private static final Map<String, BigDecimal> BARNETT_RATES =
      Map.of("HI", new BigDecimal("0.045"));

  /** TAG xưởng (chữ HOA) → bảng suất theo bang. Xưởng ngoài bảng = không thu sale tax. */
  private static final Map<String, Map<String, BigDecimal>> RATES_BY_WORKSHOP =
      Map.of("EMORY", EMORY_RATES, "BARNETT", BARNETT_RATES);

  /** Các cách report ghi nước Mỹ. */
  private static final Set<String> US_COUNTRY = Set.of("US", "USA", "UNITED STATES");

  private UsStateSaleTax() {}

  /**
   * Thuế suất của dòng; {@code null} = không thu (xưởng không có trong bảng, đơn ngoài US, thiếu
   * bang, hoặc bang không thuộc danh sách của xưởng đó).
   *
   * @param workshopTag tag xưởng của dòng (vd {@code Emory}, {@code Barnett})
   * @param country tên/mã nước nhận của đơn
   * @param addState mã bang nhận (vd {@code NY})
   */
  public static BigDecimal rateOf(String workshopTag, String country, String addState) {
    if (workshopTag == null || country == null || addState == null) {
      return null;
    }
    Map<String, BigDecimal> rates =
        RATES_BY_WORKSHOP.get(workshopTag.trim().toUpperCase(Locale.ROOT));
    if (rates == null || !US_COUNTRY.contains(country.trim().toUpperCase(Locale.ROOT))) {
      return null;
    }
    return rates.get(addState.trim().toUpperCase(Locale.ROOT));
  }

  /**
   * Tiền sale tax = {@code rate × (base + ship)}, làm tròn 2 số như report; {@code null} khi dòng
   * không thuộc bang có thuế của xưởng đó.
   */
  public static BigDecimal taxOf(
      String workshopTag, String country, String addState, BigDecimal base, BigDecimal ship) {
    BigDecimal rate = rateOf(workshopTag, country, addState);
    if (rate == null) {
      return null;
    }
    return rate.multiply(nz(base).add(nz(ship))).setScale(2, java.math.RoundingMode.HALF_UP);
  }

  private static BigDecimal nz(BigDecimal value) {
    return value == null ? BigDecimal.ZERO : value;
  }
}
