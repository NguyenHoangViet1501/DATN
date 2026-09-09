package com.leadsgen.accounting.shared.tax;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/**
 * Bảng sale tax Mỹ theo XƯỞNG × BANG — nguồn DUY NHẤT cho cả đối soát doanh thu lẫn giá vốn tự
 * tính, nên luật ở đây phải chốt bằng test.
 */
class UsStateSaleTaxTest {

  private static final BigDecimal BASE = new BigDecimal("22.66");
  private static final BigDecimal SHIP = new BigDecimal("14.06");

  @Test
  void rvprintCóBaBang_đúngSuất() {
    assertThat(UsStateSaleTax.rateOf("Emory", "United States", "HI")).isEqualByComparingTo("0.045");
    assertThat(UsStateSaleTax.rateOf("Emory", "United States", "MD")).isEqualByComparingTo("0.06");
    assertThat(UsStateSaleTax.rateOf("Emory", "United States", "NY"))
        .isEqualByComparingTo("0.0854");
  }

  /** Số của xưởng: (22.66 + 14.06) × 8.54% = 3.14. */
  @Test
  void tínhTrênBaseCộngShip_làmTròn2Số() {
    assertThat(UsStateSaleTax.taxOf("Emory", "United States", "NY", BASE, SHIP))
        .isEqualByComparingTo("3.14");
    assertThat(UsStateSaleTax.taxOf("Emory", "US", "HI", BASE, SHIP)).isEqualByComparingTo("1.65");
    assertThat(UsStateSaleTax.taxOf("Emory", "USA", "MD", BASE, SHIP)).isEqualByComparingTo("2.20");
  }

  /** CustomCat chỉ thu ở Hawaii — hai bang kia của RVPrint KHÔNG áp cho xưởng này. */
  @Test
  void customcatChỉThuỞHawaii() {
    assertThat(UsStateSaleTax.rateOf("Barnett", "United States", "HI"))
        .isEqualByComparingTo("0.045");
    assertThat(UsStateSaleTax.rateOf("Barnett", "United States", "MD")).isNull();
    assertThat(UsStateSaleTax.rateOf("Barnett", "United States", "NY")).isNull();
    assertThat(UsStateSaleTax.taxOf("Barnett", "United States", "HI", BASE, SHIP))
        .isEqualByComparingTo("1.65");
  }

  /** Xưởng không khai trong bảng → không thu, dù ship vào bang có thuế của xưởng khác. */
  @Test
  void xưởngKhôngKhai_khôngThu() {
    assertThat(UsStateSaleTax.rateOf("Matterhorn", "United States", "NY")).isNull();
    assertThat(UsStateSaleTax.rateOf(null, "United States", "NY")).isNull();
  }

  @Test
  void bangKhôngCóThuế_trảNull() {
    assertThat(UsStateSaleTax.rateOf("Emory", "United States", "CA")).isNull();
    assertThat(UsStateSaleTax.taxOf("Emory", "United States", "CA", BASE, SHIP)).isNull();
  }

  /** Nước khác dù trùng mã bang → không thu (bang chỉ có nghĩa trong nước Mỹ). */
  @Test
  void nướcNgoàiMỹ_khôngThu() {
    assertThat(UsStateSaleTax.rateOf("Emory", "Canada", "NY")).isNull();
    assertThat(UsStateSaleTax.rateOf("Emory", "Germany", "MD")).isNull();
  }

  @Test
  void thiếuNướcHoặcBang_khôngThu() {
    assertThat(UsStateSaleTax.rateOf("Emory", null, "NY")).isNull();
    assertThat(UsStateSaleTax.rateOf("Emory", "United States", null)).isNull();
  }

  /** Report ghi hoa/thường/khoảng trắng lung tung vẫn nhận đúng. */
  @Test
  void chuẩnHoáHoaThườngVàKhoảngTrắng() {
    assertThat(UsStateSaleTax.rateOf(" emory ", " united states ", " ny "))
        .isEqualByComparingTo("0.0854");
  }

  /** Ship null (xưởng chưa khai giá ship) → chỉ tính trên base. */
  @Test
  void thiếuShip_tínhTrênBase() {
    assertThat(UsStateSaleTax.taxOf("Emory", "US", "MD", BASE, null)).isEqualByComparingTo("1.36");
  }
}
