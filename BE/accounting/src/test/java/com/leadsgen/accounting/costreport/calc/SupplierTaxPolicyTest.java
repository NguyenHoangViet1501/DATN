package com.leadsgen.accounting.costreport.calc;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

/**
 * Luật thuế giá vốn phải khớp luật của đối soát doanh thu: 3 mốc công thức, gate EU/IOSS/UK, miễn
 * VAT theo seller, cộng thuế nhập khẩu.
 */
class SupplierTaxPolicyTest {

  private static final BigDecimal RATE = new BigDecimal("0.20");
  private static final BigDecimal BASE = new BigDecimal("10.00");
  private static final BigDecimal SHIP = new BigDecimal("5.00");

  private static SupplierTaxLineInfo lineAt(
      LocalDateTime paymentAt, boolean workshopEu, boolean workshopUk, String surcharge) {
    return new SupplierTaxLineInfo(
        paymentAt, workshopEu, workshopUk, false, true, new BigDecimal(surcharge));
  }

  @Test
  void trước1Thang7_dùngCôngThứcLegacy_khôngGateVùng() {
    SupplierTaxOrderInfo order = new SupplierTaxOrderInfo(RATE, false, false, false);
    SupplierTaxLineInfo line = lineAt(LocalDateTime.of(2026, 6, 30, 23, 0), false, false, "0");

    SupplierTaxAmount tax = SupplierTaxPolicy.taxOf(order, line, BASE, SHIP);

    assertThat(tax.vat()).isEqualByComparingTo("3.00"); // 20% × 15
    assertThat(tax.total()).isEqualByComparingTo("3.00");
  }

  @Test
  void cửaSổ1Thang7Đến10Thang7_thuếNhậpKhẩuKhôngVàoBaseVat() {
    SupplierTaxOrderInfo order = new SupplierTaxOrderInfo(RATE, true, false, false);
    SupplierTaxLineInfo line = lineAt(LocalDateTime.of(2026, 7, 5, 0, 0), true, false, "2.00");

    SupplierTaxAmount tax = SupplierTaxPolicy.taxOf(order, line, BASE, SHIP);

    assertThat(tax.vat()).isEqualByComparingTo("3.00"); // 20% × (10+5)
    assertThat(tax.surcharge()).isEqualByComparingTo("2.00");
    assertThat(tax.total()).isEqualByComparingTo("5.00");
  }

  @Test
  void từ10Thang7_thuếNhậpKhẩuVàoCảBaseVatVàCộngThêm() {
    SupplierTaxOrderInfo order = new SupplierTaxOrderInfo(RATE, true, false, false);
    SupplierTaxLineInfo line = lineAt(LocalDateTime.of(2026, 8, 1, 0, 0), true, false, "2.00");

    SupplierTaxAmount tax = SupplierTaxPolicy.taxOf(order, line, BASE, SHIP);

    assertThat(tax.vat()).isEqualByComparingTo("3.40"); // 20% × (10+5+2)
    assertThat(tax.total()).isEqualByComparingTo("5.40");
  }

  @Test
  void euXưởngTrongEu_sellerMiễnVat_khôngThuVat() {
    SupplierTaxOrderInfo order = new SupplierTaxOrderInfo(RATE, true, false, true);
    SupplierTaxLineInfo line = lineAt(LocalDateTime.of(2026, 8, 1, 0, 0), true, false, "0");

    assertThat(SupplierTaxPolicy.taxOf(order, line, BASE, SHIP).vat()).isEqualByComparingTo("0");
  }

  @Test
  void euXưởngNgoàiEu_cóSốIoss_khôngThuVat() {
    SupplierTaxOrderInfo order = new SupplierTaxOrderInfo(RATE, true, false, false);
    SupplierTaxLineInfo iossLine =
        new SupplierTaxLineInfo(
            LocalDateTime.of(2026, 8, 1, 0, 0), false, false, true, true, BigDecimal.ZERO);

    assertThat(SupplierTaxPolicy.taxOf(order, iossLine, BASE, SHIP).vat())
        .isEqualByComparingTo("0");
  }

  @Test
  void ukTừ10Thang7_chỉThuKhiXưởngỞUk() {
    SupplierTaxOrderInfo order = new SupplierTaxOrderInfo(RATE, false, true, false);
    LocalDateTime at = LocalDateTime.of(2026, 8, 1, 0, 0);

    assertThat(SupplierTaxPolicy.taxOf(order, lineAt(at, false, true, "0"), BASE, SHIP).vat())
        .isEqualByComparingTo("3.00");
    assertThat(SupplierTaxPolicy.taxOf(order, lineAt(at, false, false, "0"), BASE, SHIP).vat())
        .isEqualByComparingTo("0");
  }

  @Test
  void nướcKhôngCóRate_thìVatBằngKhông() {
    LocalDateTime at = LocalDateTime.of(2026, 8, 1, 0, 0);

    SupplierTaxAmount noRate =
        SupplierTaxPolicy.taxOf(
            new SupplierTaxOrderInfo(null, false, false, false),
            lineAt(at, false, false, "0"),
            BASE,
            SHIP);

    assertThat(noRate.total()).isEqualByComparingTo("0");
  }

  /**
   * Giá vốn KHÔNG bám cờ thuế của report: report để cột tax bằng 0 thì vẫn tính thuế theo quy tắc.
   * Đây là điểm cố ý khác đối soát doanh thu — xem javadoc {@link SupplierTaxPolicy}.
   */
  @Test
  void reportDòngKhôngCóThuế_vẫnTínhVatTheoQuyTắc() {
    LocalDateTime at = LocalDateTime.of(2026, 8, 1, 0, 0);
    SupplierTaxOrderInfo ukOrder = new SupplierTaxOrderInfo(RATE, false, true, false);
    // reportHasTax = false, xưởng ở UK, đơn ship UK.
    SupplierTaxLineInfo noReportTax =
        new SupplierTaxLineInfo(at, false, true, false, false, BigDecimal.ZERO);

    SupplierTaxAmount tax = SupplierTaxPolicy.taxOf(ukOrder, noReportTax, BASE, SHIP);

    assertThat(tax.vat()).isEqualByComparingTo("3.00"); // 20% × (10 + 5)
    assertThat(tax.total()).isEqualByComparingTo("3.00");
  }

  @Test
  void reportKhôngCóThuế_đơnEu_vẫnThuVatKhiKhôngCóSốIoss() {
    LocalDateTime at = LocalDateTime.of(2026, 8, 1, 0, 0);
    SupplierTaxOrderInfo euOrder = new SupplierTaxOrderInfo(RATE, true, false, false);
    SupplierTaxLineInfo noReportTax =
        new SupplierTaxLineInfo(at, true, false, false, false, new BigDecimal("1.00"));

    SupplierTaxAmount tax = SupplierTaxPolicy.taxOf(euOrder, noReportTax, BASE, SHIP);

    // Base thuế từ 10/7 gồm cả thuế nhập khẩu: 20% × (10 + 5 + 1) = 3.20, cộng 1.00 nhập khẩu.
    assertThat(tax.vat()).isEqualByComparingTo("3.20");
    assertThat(tax.total()).isEqualByComparingTo("4.20");
  }
}
