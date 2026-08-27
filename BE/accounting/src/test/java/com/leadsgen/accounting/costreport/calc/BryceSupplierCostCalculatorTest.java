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
 * Luật thu của Bryce: base chuẩn + (giá label của SKU order-with-label HOẶC 0.50 cho đơn ship US
 * STANDARD/EXPRESS — loại trừ nhau, 1 lần/package) · cột label luôn 0 · ship luôn 0 (bảng giá không
 * khai) · thuế nhập khẩu vào cột SHIP · KHÔNG thu thuế.
 */
class BryceSupplierCostCalculatorTest {

  private static final SupplierTaxOrderInfo NO_TAX = SupplierTaxOrderInfo.noTax();
  private static final LocalDateTime PAID_AT = LocalDateTime.of(2026, 8, 1, 0, 0);

  private final BryceSupplierCostCalculator calc = new BryceSupplierCostCalculator();

  /** Dòng của xưởng Bryce; {@code importSurcharge} là khoản tầng điều phối đã gắn sẵn. */
  private static SupplierCostLine line(
      String key,
      String packageId,
      String variantId,
      int qty,
      ShippingMethod method,
      String country,
      String importSurcharge) {
    return new SupplierCostLine(
        key,
        "OD1",
        packageId,
        "G|" + packageId,
        variantId,
        "loc-bryce",
        qty,
        new SupplierCostSides(1, 0, 0),
        SupplierCostServices.NONE,
        country,
        null,
        method,
        new SupplierTaxLineInfo(
            PAID_AT, false, false, false, true, new BigDecimal(importSurcharge)));
  }

  /** Dòng US, ship STANDARD, không thuế nhập khẩu. */
  private static SupplierCostLine usLine(String key, String packageId, int qty) {
    return line(key, packageId, "v1", qty, ShippingMethod.STANDARD, "US", "0");
  }

  private static Map<String, SupplierCostLineResult> byKey(List<SupplierCostLineResult> rows) {
    return rows.stream()
        .collect(Collectors.toMap(SupplierCostLineResult::lineKey, Function.identity()));
  }

  @Test
  void tagLàBryce() {
    assertThat(calc.workshopTag()).isEqualTo("Bryce");
  }

  @Test
  void đơnUsStandard_cộng0Chấm5VàoBase_shipVẫnBằngKhông() {
    // Phôi 8.00 + front 2.00 = 10.00 → ×2 = 20.00, cộng 0.50 phí ship US → base 20.50.
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .blank("v1", "8.00")
            .print("v1", SupplierFeeTypes.FRONT_PRINT, "2.00");

    SupplierCostLineResult r =
        calc.calculate(List.of(usLine("l1", "PK1", 2)), prices, NO_TAX).get(0);

    assertThat(r.baseCost()).isEqualByComparingTo("20.50");
    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
    assertThat(r.labelFee()).isEqualByComparingTo("0.00");
    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("20.50");
  }

  @Test
  void phí0Chấm5ThuMộtLầnMỗiPackage_khôngPhânBiệtBang() {
    FakeSupplierPrices prices = new FakeSupplierPrices().zone("US_STATE").blank("v1", "10.00");
    // 2 dòng cùng package → 1 lần 0.50; package khác → thu lại 0.50.
    List<SupplierCostLine> lines =
        List.of(usLine("l1", "PK1", 1), usLine("l2", "PK1", 1), usLine("l3", "PK2", 1));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices, NO_TAX));

    assertThat(rows.get("l1").baseCost()).isEqualByComparingTo("10.50");
    assertThat(rows.get("l2").baseCost()).isEqualByComparingTo("10.00");
    assertThat(rows.get("l3").baseCost()).isEqualByComparingTo("10.50");
  }

  @Test
  void đơnUsExpress_cũngThu0Chấm5() {
    FakeSupplierPrices prices = new FakeSupplierPrices().blank("v1", "10.00");
    SupplierCostLine express = line("l1", "PK1", "v1", 1, ShippingMethod.EXPRESS, "US", "0");

    SupplierCostLineResult r = calc.calculate(List.of(express), prices, NO_TAX).get(0);

    assertThat(r.baseCost()).isEqualByComparingTo("10.50");
    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void economyTrongUs_khôngThu0Chấm5() {
    FakeSupplierPrices prices = new FakeSupplierPrices().blank("v1", "10.00");
    SupplierCostLine economy = line("l1", "PK1", "v1", 1, ShippingMethod.ECONOMY, "US", "0");

    SupplierCostLineResult r = calc.calculate(List.of(economy), prices, NO_TAX).get(0);

    assertThat(r.baseCost()).isEqualByComparingTo("10.00");
  }

  @Test
  void đơnNgoàiUs_khôngThu0Chấm5_vàShipVẫnBằngKhông() {
    // Bảng giá của xưởng không khai giá ship nào → kể cả đơn quốc tế ship vẫn 0.
    FakeSupplierPrices prices = new FakeSupplierPrices().zone("WW").blank("v1", "10.00");
    SupplierCostLine intl = line("l1", "PK1", "v1", 1, ShippingMethod.STANDARD, "Germany", "0");

    SupplierCostLineResult r = calc.calculate(List.of(intl), prices, NO_TAX).get(0);

    assertThat(r.baseCost()).isEqualByComparingTo("10.00");
    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void skuOrderWithLabel_giáLabelCộngVàoBase_cộtLabelBằngKhông_vàKhôngThu0Chấm5() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .blank("v1", "10.00")
            .addon("v1", SupplierFeeTypes.ORDER_WITH_LABEL, "0.30", "0.00");
    // qty 3 nhưng khoản label vẫn 0.30 (khác Swift POD), và KHÔNG cộng thêm 0.50.
    SupplierCostLineResult r =
        calc.calculate(List.of(usLine("l1", "PK1", 3)), prices, NO_TAX).get(0);

    assertThat(r.baseCost()).isEqualByComparingTo("30.30");
    assertThat(r.labelFee()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("30.30");
  }

  @Test
  void packageTrộnSkuLabelVàSkuThường_giáLabelChỉThuMộtLần_khôngAiĂn0Chấm5() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .blank("v1", "10.00")
            .blank("v2", "10.00")
            .addon("v1", SupplierFeeTypes.ORDER_WITH_LABEL, "0.30", "0.00");
    List<SupplierCostLine> lines =
        List.of(
            usLine("l1", "PK1", 1), line("l2", "PK1", "v2", 1, ShippingMethod.STANDARD, "US", "0"));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices, NO_TAX));

    assertThat(rows.get("l1").baseCost()).isEqualByComparingTo("10.30");
    assertThat(rows.get("l1").labelFee()).isEqualByComparingTo("0.00");
    assertThat(rows.get("l2").baseCost()).isEqualByComparingTo("10.00");
    assertThat(rows.get("l2").labelFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void skuOrderWithLabelĐơnNgoàiUs_vẫnCộngGiáLabelVàoBase() {
    // Giá label không phụ thuộc vùng ship; chỉ khoản 0.50 mới xét đơn US.
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("WW")
            .blank("v1", "10.00")
            .addon("v1", SupplierFeeTypes.ORDER_WITH_LABEL, "0.30", "0.00");
    SupplierCostLine intl = line("l1", "PK1", "v1", 1, ShippingMethod.STANDARD, "Germany", "0");

    SupplierCostLineResult r = calc.calculate(List.of(intl), prices, NO_TAX).get(0);

    assertThat(r.baseCost()).isEqualByComparingTo("10.30");
    assertThat(r.labelFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void thuếNhậpKhẩuCộngVàoCộtShip_khôngVàoCộtTaxVàKhôngVàoBase() {
    FakeSupplierPrices prices = new FakeSupplierPrices().blank("v1", "10.00");
    // Tầng điều phối đã chốt 3.50 cho package (gắn vào 1 dòng).
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "PK1", "v1", 1, ShippingMethod.STANDARD, "US", "3.50"),
            usLine("l2", "PK1", 1));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices, NO_TAX));

    assertThat(rows.get("l1").shippingFee()).isEqualByComparingTo("3.50");
    assertThat(rows.get("l1").taxCost()).isEqualByComparingTo("0.00");
    assertThat(rows.get("l1").baseCost()).isEqualByComparingTo("10.50"); // 10 + 0.50 phí ship US
    assertThat(rows.get("l1").total()).isEqualByComparingTo("14.00");
    assertThat(rows.get("l2").shippingFee()).isEqualByComparingTo("0.00");
    assertThat(rows.get("l2").total()).isEqualByComparingTo("10.00");
  }

  @Test
  void khôngThuVat_dùĐơnShipVàoEu() {
    FakeSupplierPrices prices = new FakeSupplierPrices().zone("WW").blank("v1", "10.00");
    SupplierCostLine deLine = line("l1", "PK1", "v1", 1, ShippingMethod.STANDARD, "Germany", "0");
    SupplierTaxOrderInfo euOrder =
        new SupplierTaxOrderInfo(new BigDecimal("0.19"), true, false, false);

    SupplierCostLineResult r = calc.calculate(List.of(deLine), prices, euOrder).get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("10.00");
  }

  @Test
  void dòngThiếuGiáPhôi_khôngNhétPhụPhíVàoĐó() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "v-unknown", 1, ShippingMethod.STANDARD, "US", "3.50")),
                new FakeSupplierPrices(),
                NO_TAX)
            .get(0);

    assertThat(r.priced()).isFalse();
    assertThat(r.baseCost()).isEqualByComparingTo("0");
    assertThat(r.shippingFee()).isEqualByComparingTo("0");
    assertThat(r.total()).isEqualByComparingTo("0");
  }
}
