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
  void reportDòngKhôngCóThuế_hoặcNướcKhôngCóRate_thìVatBằngKhông() {
    LocalDateTime at = LocalDateTime.of(2026, 8, 1, 0, 0);
    SupplierTaxOrderInfo withRate = new SupplierTaxOrderInfo(RATE, true, false, false);
    SupplierTaxLineInfo noReportTax =
        new SupplierTaxLineInfo(at, true, false, false, false, new BigDecimal("1.00"));

    SupplierTaxAmount noTaxFlag = SupplierTaxPolicy.taxOf(withRate, noReportTax, BASE, SHIP);
    SupplierTaxAmount noRate =
        SupplierTaxPolicy.taxOf(
            new SupplierTaxOrderInfo(null, false, false, false),
            lineAt(at, false, false, "0"),
            BASE,
            SHIP);

    assertThat(noTaxFlag.vat()).isEqualByComparingTo("0");
    assertThat(noTaxFlag.total()).isEqualByComparingTo("1.00"); // vẫn còn thuế nhập khẩu
    assertThat(noRate.total()).isEqualByComparingTo("0");
  }
}
