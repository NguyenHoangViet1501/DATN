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

/**
 * Emory (tag Emory / RVPrint): base ra base · ship ra ship (chỉ khai STANDARD × US, còn lại 0) ·
 * label ra CỘT LABEL · tax = SALE TAX MỸ theo BANG nhận (HI 4.5% · MD 6% · NY 8.54%), tính trên
 * {@code base + ship}. Số theo bảng giá thật: label {@code 0.60 / 0.00}.
 */
class EmorySupplierCostCalculatorTest {

  private static final SupplierTaxOrderInfo NO_TAX = SupplierTaxOrderInfo.noTax();
  private static final LocalDateTime PAID_AT = LocalDateTime.of(2026, 8, 1, 0, 0);

  private final EmorySupplierCostCalculator calc = new EmorySupplierCostCalculator();

  private static SupplierCostLine line(
      String key,
      String packageId,
      String variantId,
      int qty,
      ShippingMethod method,
      String country,
      String surcharge) {
    return new SupplierCostLine(
        key,
        "OD1",
        packageId,
        "G|" + packageId,
        variantId,
        "loc-rvprint",
        qty,
        new SupplierCostSides(1, 0, 0),
        SupplierCostServices.NONE,
        country,
        null,
        method,
        new SupplierTaxLineInfo(PAID_AT, false, false, false, true, new BigDecimal(surcharge)));
  }

  /** Dòng ship vào một BANG của Mỹ — bang quyết định có sale tax hay không. */
  private static SupplierCostLine lineToState(String key, int qty, String addState) {
    return new SupplierCostLine(
        key,
        "OD1",
        "PK1",
        "G|PK1",
        "v1",
        "loc-rvprint",
        qty,
        new SupplierCostSides(1, 0, 0),
        SupplierCostServices.NONE,
        "US",
        addState,
        ShippingMethod.STANDARD,
        new SupplierTaxLineInfo(PAID_AT, false, false, false, true, BigDecimal.ZERO));
  }

  private static Map<String, SupplierCostLineResult> byKey(List<SupplierCostLineResult> rows) {
    return rows.stream()
        .collect(Collectors.toMap(SupplierCostLineResult::lineKey, Function.identity()));
  }

  /** v1 = nhóm "Decoration" (có giá ship); v2 = nhóm "Order With Label" (có giá label). */
  private static FakeSupplierPrices prices() {
    return new FakeSupplierPrices()
        .zone("US")
        .blank("v1", "7.00")
        .blank("v2", "7.00")
        .print("v1", SupplierFeeTypes.FRONT_PRINT, "1.50")
        .print("v2", SupplierFeeTypes.FRONT_PRINT, "1.50")
        .ship("v1", ShippingMethod.STANDARD, "US", "5.20", "1.80")
        .addon("v2", SupplierFeeTypes.ORDER_WITH_LABEL, "0.60", "0.00");
  }

  @Test
  void tagLàEmory() {
    assertThat(calc.workshopTag()).isEqualTo("Emory");
  }

  @Test
  void baseRaBase_shipRaShip() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "v1", 2, ShippingMethod.STANDARD, "US", "0")),
                prices(),
                NO_TAX)
            .get(0);

    assertThat(r.printFee()).isEqualByComparingTo("1.50");
    assertThat(r.baseCost()).isEqualByComparingTo("17.00"); // (7.00 + 1.50) × 2
    assertThat(r.shippingFee()).isEqualByComparingTo("7.00"); // first 5.20 + adding 1.80
    assertThat(r.labelFee()).isEqualByComparingTo("0.00");
    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("24.00");
  }

  @Test
  void shipThuMộtLầnMỗiShipment() {
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "PK1", "v1", 1, ShippingMethod.STANDARD, "US", "0"),
            line("l2", "PK1", "v1", 1, ShippingMethod.STANDARD, "US", "0"));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices(), NO_TAX));

    assertThat(rows.get("l1").shippingFee()).isEqualByComparingTo("5.20");
    assertThat(rows.get("l2").shippingFee()).isEqualByComparingTo("1.80");
  }

  @Test
  void methodKhôngKhaiGiá_thìShipBằngKhông() {
    // Bảng giá chỉ khai STANDARD; EXPRESS tra không ra → 0.
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "v1", 1, ShippingMethod.EXPRESS, "US", "0")),
                prices(),
                NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
    assertThat(r.baseCost()).isEqualByComparingTo("8.50");
  }

  @Test
  void zoneKhôngKhaiGiá_thìShipBằngKhông() {
    // Đơn ngoài US → zone WW, bảng giá chỉ khai zone US → 0, KHÔNG fallback sang giá US.
    FakeSupplierPrices ww = prices().zone("WW");

    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "v1", 1, ShippingMethod.STANDARD, "Germany", "0")),
                ww,
                NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void skuOrderWithLabel_giáLabelỞCộtLabel_khôngVàoBaseHayShip() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "v2", 3, ShippingMethod.STANDARD, "US", "0")),
                prices(),
                NO_TAX)
            .get(0);

    assertThat(r.labelFee()).isEqualByComparingTo("0.60"); // 1 lần / package, không × qty
    assertThat(r.baseCost()).isEqualByComparingTo("25.50"); // (7.00 + 1.50) × 3
    assertThat(r.shippingFee()).isEqualByComparingTo("0.00"); // nhóm này không khai giá ship
    assertThat(r.total()).isEqualByComparingTo("26.10");
  }

  @Test
  void giáLabelThuMộtLầnMỗiPackage() {
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "PK1", "v2", 1, ShippingMethod.STANDARD, "US", "0"),
            line("l2", "PK1", "v2", 1, ShippingMethod.STANDARD, "US", "0"),
            line("l3", "PK2", "v2", 1, ShippingMethod.STANDARD, "US", "0"));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices(), NO_TAX));

    assertThat(rows.get("l1").labelFee()).isEqualByComparingTo("0.60");
    assertThat(rows.get("l2").labelFee()).isEqualByComparingTo("0.00");
    assertThat(rows.get("l3").labelFee()).isEqualByComparingTo("0.60");
  }

  /**
   * Số thật của đơn A35944-CT-5781567 (bang NY): base 22.66 + ship 14.06 = 36.72, thuế suất 0.0854
   * → 3.135888 → làm tròn 3.14, khớp cột SUP_TAX_COST của report.
   */
  @Test
  void cóSaleTax_thìThuThuếSuấtNhânBaseCộngShip() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("US")
            .blank("v1", "22.66")
            .ship("v1", ShippingMethod.STANDARD, "US", "14.06", "0.00");

    SupplierCostLineResult r =
        calc.calculate(List.of(lineToState("l1", 1, "NY")), prices, NO_TAX).get(0);

    assertThat(r.baseCost()).isEqualByComparingTo("22.66");
    assertThat(r.shippingFee()).isEqualByComparingTo("14.06");
    assertThat(r.taxCost()).isEqualByComparingTo("3.14");
    assertThat(r.total()).isEqualByComparingTo("39.86");
  }

  @Test
  void saleTaxTínhTrênSốTựTính_khôngLấyAmountCủaXưởng() {
    // base/ship của mình khác số xưởng → thuế phải theo số của mình: (7.00 + 5.20) × 8.54%.
    SupplierCostLineResult r =
        calc.calculate(List.of(lineToState("l1", 1, "NY")), prices(), NO_TAX).get(0);

    assertThat(r.baseCost()).isEqualByComparingTo("8.50"); // 7.00 + 1.50 phí in
    assertThat(r.shippingFee()).isEqualByComparingTo("5.20");
    assertThat(r.taxCost()).isEqualByComparingTo("1.17"); // 13.70 × 0.0854 = 1.17
  }

  /** Ba bang có thuế, mỗi bang một suất — tính trên (base + ship) = 13.70. */
  @Test
  void baBangCóThuế_mỗiBangMộtSuất() {
    assertThat(taxOfState("HI")).isEqualByComparingTo("0.62"); // 13.70 × 4.5%
    assertThat(taxOfState("MD")).isEqualByComparingTo("0.82"); // 13.70 × 6%
    assertThat(taxOfState("NY")).isEqualByComparingTo("1.17"); // 13.70 × 8.54%
  }

  private BigDecimal taxOfState(String addState) {
    return calc.calculate(List.of(lineToState("l1", 1, addState)), prices(), NO_TAX)
        .get(0)
        .taxCost();
  }

  /** Bang KHÔNG nằm trong 3 bang có thuế (vd California) → thuế 0. */
  @Test
  void bangKhácKhôngThuThuế() {
    assertThat(taxOfState("CA")).isEqualByComparingTo("0.00");
  }

  @Test
  void dòngThiếuBang_thìKhôngCóSaleTax() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "v1", 1, ShippingMethod.STANDARD, "US", "0")),
                prices(),
                NO_TAX)
            .get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
  }

  @Test
  void khôngThuThuế_kểCảĐơnEuVàThuếNhậpKhẩuĐãGắnSẵn() {
    SupplierTaxOrderInfo euOrder =
        new SupplierTaxOrderInfo(new BigDecimal("0.19"), true, false, false);
    SupplierCostLine deLine =
        line("l1", "PK1", "v1", 1, ShippingMethod.STANDARD, "Germany", "3.00");

    SupplierCostLineResult r = calc.calculate(List.of(deLine), prices().zone("WW"), euOrder).get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("8.50");
  }

  @Test
  void thiếuGiáPhôi_đánhDấuKhôngTínhĐược() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "v-unknown", 1, ShippingMethod.STANDARD, "US", "0")),
                new FakeSupplierPrices(),
                NO_TAX)
            .get(0);

    assertThat(r.priced()).isFalse();
    assertThat(r.missingReason()).contains("giá trả sup");
  }
}
