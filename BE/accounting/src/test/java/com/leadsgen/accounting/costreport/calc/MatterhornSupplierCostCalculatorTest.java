package com.leadsgen.accounting.costreport.calc;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.supplier.domain.SupplierFeeTypes;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Công thức giá vốn Matterhorn: base + phí in + priority · ship · label(+ProActive) · tax. */
class MatterhornSupplierCostCalculatorTest {

  private static final SupplierTaxOrderInfo NO_TAX = SupplierTaxOrderInfo.noTax();

  private final MatterhornSupplierCostCalculator calc = new MatterhornSupplierCostCalculator();

  /** Dòng cơ bản: 1 shipment, không dịch vụ, không thuế. */
  private static SupplierCostLine line(
      String key, String variantId, int qty, int front, int back, int other) {
    return new SupplierCostLine(
        key,
        "OD1",
        "PK1",
        "G|SG1",
        variantId,
        "loc-tsc",
        qty,
        new SupplierCostSides(front, back, other),
        SupplierCostServices.NONE,
        "US",
        null,
        ShippingMethod.STANDARD,
        SupplierTaxLineInfo.none());
  }

  private static SupplierCostLine withServices(
      String key, String shipmentKey, int qty, SupplierCostServices services) {
    return new SupplierCostLine(
        key,
        "OD1",
        "PK1",
        shipmentKey,
        "v1",
        "loc",
        qty,
        new SupplierCostSides(1, 0, 0),
        services,
        "US",
        null,
        ShippingMethod.STANDARD,
        SupplierTaxLineInfo.none());
  }

  /** Dòng bật Priority, đặt được package để kiểm tra luật gom theo package. */
  private static SupplierCostLine priorityLine(
      String key, String packageId, String shipmentKey, int qty) {
    return new SupplierCostLine(
        key,
        "OD1",
        packageId,
        shipmentKey,
        "v1",
        "loc",
        qty,
        new SupplierCostSides(1, 0, 0),
        new SupplierCostServices(true, false, false),
        "US",
        null,
        ShippingMethod.STANDARD,
        SupplierTaxLineInfo.none());
  }

  private static Map<String, SupplierCostLineResult> byKey(List<SupplierCostLineResult> rows) {
    return rows.stream()
        .collect(Collectors.toMap(SupplierCostLineResult::lineKey, Function.identity()));
  }

  @Test
  void baseGồmPhôiVàMọiMặtIn_nhânQty() {
    // Blank 11.33 + front 3.50 + back 3.50 = 18.33 → ×2 = 36.66. Matterhorn không có giá ship → 0.
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .blank("v1", "11.33")
            .print("v1", SupplierFeeTypes.FRONT_PRINT, "3.50")
            .print("v1", SupplierFeeTypes.BACK_PRINT, "3.50");

    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "v1", 2, 1, 1, 0)), prices, NO_TAX).get(0);

    assertThat(r.priced()).isTrue();
    assertThat(r.printFee()).isEqualByComparingTo("7.00");
    assertThat(r.baseCost()).isEqualByComparingTo("36.66");
    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
    assertThat(r.labelFee()).isEqualByComparingTo("0.00");
    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("36.66");
  }

  @Test
  void mặtInThiếuGiáRiêng_fallbackVềGiáMặtTrước() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .blank("v1", "5.00")
            .print("v1", SupplierFeeTypes.FRONT_PRINT, "2.00");

    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "v1", 1, 1, 1, 1)), prices, NO_TAX).get(0);

    assertThat(r.printFee()).isEqualByComparingTo("6.00");
    assertThat(r.baseCost()).isEqualByComparingTo("11.00");
  }

  @Test
  void priorityThuTheoPackage_itemĐầuFirstCácItemSauAdding() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .blank("v1", "10.00")
            .addon("v1", SupplierFeeTypes.PRIORITY, "0.50", "0.25");
    // 1 package, 3 quantity → 0.50 + 0.25 + 0.25.
    SupplierCostLine withPriority = priorityLine("l1", "PK1", "G|SG1", 3);

    SupplierCostLineResult r = calc.calculate(List.of(withPriority), prices, NO_TAX).get(0);

    assertThat(r.priorityFee()).isEqualByComparingTo("1.00");
    assertThat(r.baseCost()).isEqualByComparingTo("31.00"); // 10×3 + 1.00
  }

  @Test
  void priorityChỉThuFirstMộtLần_khiNhiềuDòngCùngPackage() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .blank("v1", "10.00")
            .addon("v1", SupplierFeeTypes.PRIORITY, "0.50", "0.25");
    // 2 dòng SKU khác nhau, CÙNG package, mỗi dòng qty 1 → 0.50 + 0.25 (không phải 0.50 × 2).
    List<SupplierCostLine> lines =
        List.of(priorityLine("l1", "PK1", "G|SG1", 1), priorityLine("l2", "PK1", "G|SG1", 1));

    Map<String, SupplierCostLineResult> byKey = byKey(calc.calculate(lines, prices, NO_TAX));

    assertThat(byKey.get("l1").priorityFee()).isEqualByComparingTo("0.50");
    assertThat(byKey.get("l2").priorityFee()).isEqualByComparingTo("0.25");
  }

  @Test
  void priorityThuFirstLạiChoMỗiPackage_kểCảCùngShippingGroup() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .blank("v1", "10.00")
            .addon("v1", SupplierFeeTypes.PRIORITY, "0.50", "0.25");
    // Cùng shipping_group nhưng KHÁC package → mỗi package vẫn 1 lần first. Đây là điểm priority
    // khác ship/label (ship/label gom theo shipping_group nên chỉ thu first 1 lần cho cả 2).
    List<SupplierCostLine> lines =
        List.of(priorityLine("l1", "PK1", "G|SG1", 1), priorityLine("l2", "PK2", "G|SG1", 1));

    Map<String, SupplierCostLineResult> byKey = byKey(calc.calculate(lines, prices, NO_TAX));

    assertThat(byKey.get("l1").priorityFee()).isEqualByComparingTo("0.50");
    assertThat(byKey.get("l2").priorityFee()).isEqualByComparingTo("0.50");
  }

  @Test
  void priorityBằngKhôngKhiDòngKhôngBậtDịchVụ() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .blank("v1", "10.00")
            .addon("v1", SupplierFeeTypes.PRIORITY, "0.50", "0.25");
    SupplierCostLine noPriority = withServices("l1", "G|SG1", 2, SupplierCostServices.NONE);

    SupplierCostLineResult r = calc.calculate(List.of(noPriority), prices, NO_TAX).get(0);

    assertThat(r.priorityFee()).isEqualByComparingTo("0.00");
    assertThat(r.baseCost()).isEqualByComparingTo("20.00");
  }

  @Test
  void shipThuMộtLầnMỗiShipment_dòngFirstLàDòngChênhLớnNhất() {
    // Xưởng CÓ giá ship: dòng A 4.99/1.50, dòng B 4.99/1.99 → first là A (chênh 3.49 > 3.00).
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("US")
            .blank("vA", "5.00")
            .blank("vB", "5.00")
            .ship("vA", ShippingMethod.STANDARD, "US", "4.99", "1.50")
            .ship("vB", ShippingMethod.STANDARD, "US", "4.99", "1.99");

    Map<String, SupplierCostLineResult> rows =
        byKey(
            calc.calculate(
                List.of(line("a", "vA", 1, 1, 0, 0), line("b", "vB", 1, 1, 0, 0)), prices, NO_TAX));

    assertThat(rows.get("a").shippingFee()).isEqualByComparingTo("4.99");
    assertThat(rows.get("b").shippingFee()).isEqualByComparingTo("1.99");
  }

  @Test
  void shipShipmentKhácNhau_mỗiShipmentThuFirstRiêng() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("US")
            .blank("v1", "5.00")
            .ship("v1", ShippingMethod.STANDARD, "US", "4.99", "1.50");
    SupplierCostLine other = withServices("b", "G|SG2", 1, SupplierCostServices.NONE);

    Map<String, SupplierCostLineResult> rows =
        byKey(calc.calculate(List.of(line("a", "v1", 1, 1, 0, 0), other), prices, NO_TAX));

    assertThat(rows.get("a").shippingFee()).isEqualByComparingTo("4.99");
    assertThat(rows.get("b").shippingFee()).isEqualByComparingTo("4.99");
  }

  @Test
  void labelThuMộtLầnMỗiShipment_vàCộngProActiveKhiXưởngCóGiá() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .blank("v1", "5.00")
            .addon("v1", SupplierFeeTypes.ORDER_WITH_LABEL, "0.50", "0.25")
            .addon("v1", SupplierFeeTypes.PROACTIVE_TRACKING, "0.30", null);
    SupplierCostLine a = withServices("a", "G|SG1", 2, new SupplierCostServices(false, true, true));
    SupplierCostLine b =
        withServices("b", "G|SG1", 1, new SupplierCostServices(false, true, false));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(List.of(a, b), prices, NO_TAX));

    // a: first 0.50 + adding 0.25×(2−1) = 0.75, cộng ProActive 0.30 → 1.05. b: adding×qty = 0.25.
    assertThat(rows.get("a").labelFee()).isEqualByComparingTo("1.05");
    assertThat(rows.get("a").proactiveFee()).isEqualByComparingTo("0.30");
    assertThat(rows.get("b").labelFee()).isEqualByComparingTo("0.25");
  }

  @Test
  void labelKhôngThuKhiReportKhôngBậtDịchVụ() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .blank("v1", "5.00")
            .addon("v1", SupplierFeeTypes.ORDER_WITH_LABEL, "0.50", "0.25");

    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "v1", 1, 1, 0, 0)), prices, NO_TAX).get(0);

    assertThat(r.labelFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void đơnEu_khôngThuVatIoss_vìXưởngỞUsKhôngThuHộ() {
    // Đơn EU, xưởng ngoài EU (Matterhorn/US) → công thức chuẩn sẽ vào nhánh IOSS và thu VAT; xưởng
    // này thì KHÔNG (IOSS thu hộ seller, không phải tiền trả xưởng).
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("C_DE")
            .blank("v1", "10.00")
            .ship("v1", ShippingMethod.STANDARD, "C_DE", "5.00", "1.00");
    SupplierCostLine deLine =
        new SupplierCostLine(
            "l1",
            "OD1",
            "PK1",
            "G|SG1",
            "v1",
            "loc",
            1,
            SupplierCostSides.NONE,
            SupplierCostServices.NONE,
            "DE",
            null,
            ShippingMethod.STANDARD,
            new SupplierTaxLineInfo(
                LocalDateTime.of(2026, 8, 1, 0, 0), false, false, false, true, BigDecimal.ZERO));
    SupplierTaxOrderInfo taxInfo =
        new SupplierTaxOrderInfo(new BigDecimal("0.19"), true, false, false);

    SupplierCostLineResult r = calc.calculate(List.of(deLine), prices, taxInfo).get(0);

    assertThat(r.baseCost()).isEqualByComparingTo("10.00");
    assertThat(r.shippingFee()).isEqualByComparingTo("5.00");
    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("15.00");
  }

  /**
   * Thuế NHẬP KHẨU vẫn thu (chi phí thật của lô hàng), chỉ VAT/IOSS là bỏ. Khoản này tầng điều phối
   * chốt sẵn theo payment_date rồi gắn vào dòng.
   */
  @Test
  void thuếNhậpKhẩuVẫnThu_dùBỏVatIoss() {
    FakeSupplierPrices prices = new FakeSupplierPrices().blank("v1", "10.00");
    SupplierCostLine withSurcharge =
        new SupplierCostLine(
            "l1",
            "OD1",
            "PK1",
            "G|SG1",
            "v1",
            "loc",
            1,
            SupplierCostSides.NONE,
            SupplierCostServices.NONE,
            "DE",
            null,
            ShippingMethod.STANDARD,
            new SupplierTaxLineInfo(
                LocalDateTime.of(2026, 8, 1, 0, 0),
                false,
                false,
                false,
                true,
                new BigDecimal("3.50")));
    SupplierTaxOrderInfo taxInfo =
        new SupplierTaxOrderInfo(new BigDecimal("0.19"), true, false, false);

    SupplierCostLineResult r = calc.calculate(List.of(withSurcharge), prices, taxInfo).get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("3.50"); // chỉ thuế nhập khẩu, không VAT
    assertThat(r.total()).isEqualByComparingTo("13.50");
  }

  @Test
  void giáLấyTheoĐỢTHiệuLựcỞPaymentDateCủaĐơn() {
    // 2 đợt giá: từ 1/6 blank 10.00, từ 1/8 blank 12.00. Đơn thanh toán 15/7 phải ăn giá đợt 1/6.
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .from(LocalDateTime.of(2026, 6, 1, 0, 0))
            .blank("v1", "10.00")
            .from(LocalDateTime.of(2026, 8, 1, 0, 0))
            .blank("v1", "12.00");

    SupplierCostLineResult july =
        calc.calculate(List.of(paidAt(2026, 7, 15)), prices, NO_TAX).get(0);
    SupplierCostLineResult august =
        calc.calculate(List.of(paidAt(2026, 8, 20)), prices, NO_TAX).get(0);

    assertThat(july.baseCost()).isEqualByComparingTo("10.00");
    assertThat(august.baseCost()).isEqualByComparingTo("12.00");
  }

  /** Dòng 1 sản phẩm, không mặt in, thanh toán vào ngày chỉ định. */
  private static SupplierCostLine paidAt(int year, int month, int day) {
    return new SupplierCostLine(
        "l1",
        "OD1",
        "PK1",
        "G|SG1",
        "v1",
        "loc",
        1,
        SupplierCostSides.NONE,
        SupplierCostServices.NONE,
        "US",
        null,
        ShippingMethod.STANDARD,
        new SupplierTaxLineInfo(
            LocalDateTime.of(year, month, day, 0, 0), false, false, false, false, BigDecimal.ZERO));
  }

  @Test
  void thiếuVariantHoặcThiếuGiáPhôi_đánhDấuKhôngTínhĐược() {
    FakeSupplierPrices prices = new FakeSupplierPrices();

    SupplierCostLineResult noVariant =
        calc.calculate(List.of(line("l1", null, 1, 1, 0, 0)), prices, NO_TAX).get(0);
    SupplierCostLineResult noPrice =
        calc.calculate(List.of(line("l2", "v-unknown", 1, 1, 0, 0)), prices, NO_TAX).get(0);

    assertThat(noVariant.priced()).isFalse();
    assertThat(noVariant.missingReason()).contains("variant");
    assertThat(noPrice.priced()).isFalse();
    assertThat(noPrice.missingReason()).contains("giá trả sup");
    assertThat(noPrice.total()).isEqualByComparingTo("0");
  }
}
