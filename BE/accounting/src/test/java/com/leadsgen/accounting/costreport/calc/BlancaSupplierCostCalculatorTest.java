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
 * Blanca: base chuẩn · ship = giá bảng giá cho sản phẩm thường, còn SKU order-with-label thì GIÁ
 * LABEL vào cột SHIP · cột label và cột tax luôn 0.
 */
class BlancaSupplierCostCalculatorTest {

  private static final SupplierTaxOrderInfo NO_TAX = SupplierTaxOrderInfo.noTax();

  private final BlancaSupplierCostCalculator calc = new BlancaSupplierCostCalculator();

  private static SupplierCostLine line(
      String key, String packageId, String variantId, int qty, int front, int back) {
    return new SupplierCostLine(
        key,
        "OD1",
        packageId,
        "G|" + packageId,
        variantId,
        "loc-beeful",
        qty,
        new SupplierCostSides(front, back, 0),
        SupplierCostServices.NONE,
        "GB",
        null,
        ShippingMethod.STANDARD,
        SupplierTaxLineInfo.none());
  }

  private static Map<String, SupplierCostLineResult> byKey(List<SupplierCostLineResult> rows) {
    return rows.stream()
        .collect(Collectors.toMap(SupplierCostLineResult::lineKey, Function.identity()));
  }

  @Test
  void tagLàBlanca() {
    assertThat(calc.workshopTag()).isEqualTo("Blanca");
  }

  @Test
  void baseGồmPhôiVàCácMặtIn_nhânQty() {
    // Phôi 5.00 + front 1.50 + back 1.50 = 8.00 → ×2 = 16.00.
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("C_GB")
            .blank("v1", "5.00")
            .print("v1", SupplierFeeTypes.FRONT_PRINT, "1.50");

    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "PK1", "v1", 2, 1, 1)), prices, NO_TAX).get(0);

    assertThat(r.printFee()).isEqualByComparingTo("3.00");
    assertThat(r.baseCost()).isEqualByComparingTo("16.00");
    assertThat(r.total()).isEqualByComparingTo("16.00");
  }

  @Test
  void sảnPhẩmThường_shipLấyGiáBảngGiáTheoZone() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("C_GB")
            .blank("v1", "5.00")
            .ship("v1", ShippingMethod.STANDARD, "C_GB", "4.00", "1.00");
    List<SupplierCostLine> lines =
        List.of(line("l1", "PK1", "v1", 1, 1, 0), line("l2", "PK1", "v1", 1, 1, 0));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices, NO_TAX));

    assertThat(rows.get("l1").shippingFee()).isEqualByComparingTo("4.00");
    assertThat(rows.get("l2").shippingFee()).isEqualByComparingTo("1.00");
    assertThat(rows.get("l1").labelFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void khôngKhaiGiáShip_shipBằngKhông() {
    FakeSupplierPrices prices = new FakeSupplierPrices().zone("WW").blank("v1", "5.00");

    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "PK1", "v1", 1, 1, 0)), prices, NO_TAX).get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void skuOrderWithLabel_giáLabelVàoCộtShip_khôngVàoCộtLabel() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("C_GB")
            .blank("v1", "5.00")
            .addon("v1", SupplierFeeTypes.ORDER_WITH_LABEL, "0.80", "0.00");

    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "PK1", "v1", 1, 1, 0)), prices, NO_TAX).get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("0.80");
    assertThat(r.labelFee()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("5.80");
  }

  @Test
  void giáLabelThuMộtLầnMỗiPackage_khôngNhânQty() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("C_GB")
            .blank("v1", "5.00")
            .addon("v1", SupplierFeeTypes.ORDER_WITH_LABEL, "0.80", "0.00");
    // 2 dòng cùng package → 1 lần 0.80; package khác → thu lại.
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "PK1", "v1", 3, 1, 0),
            line("l2", "PK1", "v1", 1, 1, 0),
            line("l3", "PK2", "v1", 1, 1, 0));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices, NO_TAX));

    assertThat(rows.get("l1").shippingFee()).isEqualByComparingTo("0.80");
    assertThat(rows.get("l2").shippingFee()).isEqualByComparingTo("0.00");
    assertThat(rows.get("l3").shippingFee()).isEqualByComparingTo("0.80");
  }

  @Test
  void sảnPhẩmThườngTrongCùngĐơn_khôngĂnGiáLabelCủaSkuKhác() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("C_GB")
            .blank("v1", "5.00")
            .blank("v2", "5.00")
            .addon("v1", SupplierFeeTypes.ORDER_WITH_LABEL, "0.80", "0.00");
    List<SupplierCostLine> lines =
        List.of(line("l1", "PK1", "v1", 1, 1, 0), line("l2", "PK2", "v2", 1, 1, 0));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices, NO_TAX));

    assertThat(rows.get("l1").shippingFee()).isEqualByComparingTo("0.80");
    assertThat(rows.get("l2").shippingFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void khôngThuThuế_kểCảĐơnEu() {
    FakeSupplierPrices prices = new FakeSupplierPrices().zone("C_DE").blank("v1", "10.00");
    SupplierCostLine deLine =
        new SupplierCostLine(
            "l1",
            "OD1",
            "PK1",
            "G|SG1",
            "v1",
            "loc-beeful",
            1,
            SupplierCostSides.NONE,
            SupplierCostServices.NONE,
            "DE",
            null,
            ShippingMethod.STANDARD,
            new SupplierTaxLineInfo(
                LocalDateTime.of(2026, 8, 1, 0, 0), false, false, false, true, BigDecimal.ZERO));
    SupplierTaxOrderInfo euOrder =
        new SupplierTaxOrderInfo(new BigDecimal("0.19"), true, false, false);

    SupplierCostLineResult r = calc.calculate(List.of(deLine), prices, euOrder).get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("10.00");
  }

  @Test
  void dòngThiếuGiáPhôi_khôngNhétGiáLabelVàoĐó() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("C_GB")
            .addon("v-unknown", SupplierFeeTypes.ORDER_WITH_LABEL, "0.80", "0.00");

    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "PK1", "v-unknown", 1, 1, 0)), prices, NO_TAX).get(0);

    assertThat(r.priced()).isFalse();
    assertThat(r.shippingFee()).isEqualByComparingTo("0");
    assertThat(r.total()).isEqualByComparingTo("0");
  }
}
