package com.leadsgen.accounting.shared.tax;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/**
 * Bảng sale tax Mỹ theo bang của RVPrint — nguồn DUY NHẤT cho cả đối soát doanh thu lẫn giá vốn tự
 * tính, nên luật ở đây phải chốt bằng test.
 */
class UsStateSaleTaxTest {

  private static final BigDecimal BASE = new BigDecimal("22.66");
  private static final BigDecimal SHIP = new BigDecimal("14.06");

  @Test
  void baBangCóThuế_đúngSuất() {
    assertThat(UsStateSaleTax.rateOf("United States", "HI")).isEqualByComparingTo("0.045");
    assertThat(UsStateSaleTax.rateOf("United States", "MD")).isEqualByComparingTo("0.06");
    assertThat(UsStateSaleTax.rateOf("United States", "NY")).isEqualByComparingTo("0.0854");
  }

  /** Số của xưởng: (22.66 + 14.06) × 8.54% = 3.14. */
  @Test
  void tínhTrênBaseCộngShip_làmTròn2Số() {
    assertThat(UsStateSaleTax.taxOf("United States", "NY", BASE, SHIP))
        .isEqualByComparingTo("3.14");
    assertThat(UsStateSaleTax.taxOf("US", "HI", BASE, SHIP)).isEqualByComparingTo("1.65");
    assertThat(UsStateSaleTax.taxOf("USA", "MD", BASE, SHIP)).isEqualByComparingTo("2.20");
  }

  @Test
  void bangKhôngCóThuế_trảNull() {
    assertThat(UsStateSaleTax.rateOf("United States", "CA")).isNull();
    assertThat(UsStateSaleTax.taxOf("United States", "CA", BASE, SHIP)).isNull();
  }

  /** Nước khác dù trùng mã bang → không thu (bang chỉ có nghĩa trong nước Mỹ). */
  @Test
  void nướcNgoàiMỹ_khôngThu() {
    assertThat(UsStateSaleTax.rateOf("Canada", "NY")).isNull();
    assertThat(UsStateSaleTax.rateOf("Germany", "MD")).isNull();
  }

  @Test
  void thiếuNướcHoặcBang_khôngThu() {
    assertThat(UsStateSaleTax.rateOf(null, "NY")).isNull();
    assertThat(UsStateSaleTax.rateOf("United States", null)).isNull();
  }

  /** Report ghi hoa/thường/khoảng trắng lung tung vẫn nhận đúng. */
  @Test
  void chuẩnHoáHoaThườngVàKhoảngTrắng() {
    assertThat(UsStateSaleTax.rateOf(" united states ", " ny ")).isEqualByComparingTo("0.0854");
  }

  /** Ship null (xưởng chưa khai giá ship) → chỉ tính trên base. */
  @Test
  void thiếuShip_tínhTrênBase() {
    assertThat(UsStateSaleTax.taxOf("US", "MD", BASE, null)).isEqualByComparingTo("1.36");
  }
}
