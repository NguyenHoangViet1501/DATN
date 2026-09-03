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
 * Luật thu của Helia: base chuẩn · label = giá bảng giá của SKU order-with-label, HOẶC 0.50/package
 * cho đơn ship trong US khi package không có giá label (hai khoản không cộng dồn) · thuế nhập khẩu
 * vào cột SHIP · KHÔNG thu thuế.
 */
class HeliaSupplierCostCalculatorTest {

  private static final SupplierTaxOrderInfo NO_TAX = SupplierTaxOrderInfo.noTax();
  private static final LocalDateTime PAID_AT = LocalDateTime.of(2026, 8, 1, 0, 0);

  private final HeliaSupplierCostCalculator calc = new HeliaSupplierCostCalculator();

  /** Dòng của xưởng Helia; {@code importSurcharge} là khoản tầng điều phối đã gắn sẵn. */
  private static SupplierCostLine line(
      String key,
      String packageId,
      String variantId,
      int qty,
      ShippingMethod method,
      String country,
      SupplierCostServices services,
      String importSurcharge) {
    return new SupplierCostLine(
        key,
        "OD1",
        packageId,
        "G|" + packageId,
        variantId,
        "loc-uspf",
        qty,
        new SupplierCostSides(1, 0, 0),
        services,
        country,
        null,
        method,
        new SupplierTaxLineInfo(
            PAID_AT, false, false, false, true, new BigDecimal(importSurcharge)));
  }

  /** Dòng US, ship STANDARD, không dịch vụ, không thuế nhập khẩu. */
  private static SupplierCostLine usLine(String key, String packageId, int qty) {
    return line(
        key, packageId, "v1", qty, ShippingMethod.STANDARD, "US", SupplierCostServices.NONE, "0");
  }

  private static Map<String, SupplierCostLineResult> byKey(List<SupplierCostLineResult> rows) {
    return rows.stream()
        .collect(Collectors.toMap(SupplierCostLineResult::lineKey, Function.identity()));
  }

  @Test
  void tagLàHelia_khôngPhảiTênHiểnThịUsPrintFactory() {
    assertThat(calc.workshopTag()).isEqualTo("Helia");
  }

  @Test
  void baseTínhNhưChuẩn_shipStandardTrongUsBằngKhôngNhưngLabelThu0Chấm5() {
    // Phôi 8.00 + front 2.00 = 10.00 → ×2 = 20.00. Bảng giá không khai ship STANDARD US → ship 0,
    // nhưng đơn US standard vẫn phải thu phí nhãn 0.50 / package.
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .blank("v1", "8.00")
            .print("v1", SupplierFeeTypes.FRONT_PRINT, "2.00");

    SupplierCostLineResult r =
        calc.calculate(List.of(usLine("l1", "PK1", 2)), prices, NO_TAX).get(0);

    assertThat(r.baseCost()).isEqualByComparingTo("20.00");
    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
    assertThat(r.labelFee()).isEqualByComparingTo("0.50");
    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("20.50");
  }

  @Test
  void phíNhãn0Chấm5ThuMộtLầnMỗiPackage_khôngPhânBiệtBang() {
    FakeSupplierPrices prices = new FakeSupplierPrices().zone("US_STATE").blank("v1", "10.00");
    // 2 dòng cùng package → 1 lần 0.50; dòng của package khác → thu lại 0.50.
    List<SupplierCostLine> lines =
        List.of(usLine("l1", "PK1", 1), usLine("l2", "PK1", 1), usLine("l3", "PK2", 1));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices, NO_TAX));

    assertThat(rows.get("l1").labelFee()).isEqualByComparingTo("0.50");
    assertThat(rows.get("l2").labelFee()).isEqualByComparingTo("0.00");
    assertThat(rows.get("l3").labelFee()).isEqualByComparingTo("0.50");
  }

  @Test
  void expressVàoUs_thuCảGiáShipLẫnPhíNhãn0Chấm5() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .blank("v1", "10.00")
            .ship("v1", ShippingMethod.EXPRESS, "US", "12.00", "3.00");
    SupplierCostLine express =
        line("l1", "PK1", "v1", 1, ShippingMethod.EXPRESS, "US", SupplierCostServices.NONE, "0");

    SupplierCostLineResult r = calc.calculate(List.of(express), prices, NO_TAX).get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("12.00");
    assertThat(r.labelFee()).isEqualByComparingTo("0.50");
    assertThat(r.total()).isEqualByComparingTo("22.50");
  }

  @Test
  void economyTrongUs_khôngThuPhíNhãn() {
    // Chỉ STANDARD và EXPRESS bị thu phí nhãn; method khác không.
    FakeSupplierPrices prices = new FakeSupplierPrices().blank("v1", "10.00");
    SupplierCostLine economy =
        line("l1", "PK1", "v1", 1, ShippingMethod.ECONOMY, "US", SupplierCostServices.NONE, "0");

    SupplierCostLineResult r = calc.calculate(List.of(economy), prices, NO_TAX).get(0);

    assertThat(r.labelFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void đơnNgoàiUs_khôngThuPhíNhãn_chỉThuGiáShipCủaBảngGiá() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("WW")
            .blank("v1", "10.00")
            .ship("v1", ShippingMethod.STANDARD, "WW", "6.00", "2.00");
    SupplierCostLine intl =
        line(
            "l1",
            "PK1",
            "v1",
            1,
            ShippingMethod.STANDARD,
            "Germany",
            SupplierCostServices.NONE,
            "0");

    SupplierCostLineResult r = calc.calculate(List.of(intl), prices, NO_TAX).get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("6.00");
    assertThat(r.labelFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void skuOrderWithLabel_thuĐúngGiáBảngGiáMộtLầnMỗiPackage_khôngPhụPhíMỗiItem() {
    // Zone WW để tách khỏi phí nhãn 0.50 của đơn US: label chỉ còn đúng giá bảng giá.
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("WW")
            .blank("v1", "10.00")
            .addon("v1", SupplierFeeTypes.ORDER_WITH_LABEL, "0.30", "0.00");
    // qty 3 nhưng vẫn 0.30 — KHÁC Swift POD (bên đó cộng thêm 0.25 × qty).
    SupplierCostLine labelSku =
        line(
            "l1",
            "PK1",
            "v1",
            3,
            ShippingMethod.STANDARD,
            "Germany",
            SupplierCostServices.NONE,
            "0");

    SupplierCostLineResult r = calc.calculate(List.of(labelSku), prices, NO_TAX).get(0);

    assertThat(r.labelFee()).isEqualByComparingTo("0.30");
  }

  @Test
  void skuOrderWithLabelĐơnUs_chỉThuGiáBảngGiá_khôngCộngThêmPhíNhãn() {
    // Luật xưởng: có giá label rồi thì lấy đúng giá đó, KHÔNG cộng dồn 0.50.
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .blank("v1", "10.00")
            .addon("v1", SupplierFeeTypes.ORDER_WITH_LABEL, "0.30", "0.00");

    SupplierCostLineResult r =
        calc.calculate(List.of(usLine("l1", "PK1", 2)), prices, NO_TAX).get(0);

    assertThat(r.labelFee()).isEqualByComparingTo("0.30");
    assertThat(r.total()).isEqualByComparingTo("20.30");
  }

  @Test
  void packageTrộnSkuLabelVàSkuThường_khôngThuThêmPhíNhãnChoPackageĐó() {
    // Package đã có giá label (từ SKU order-with-label) → cả package không ăn thêm 0.50.
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .blank("v1", "10.00")
            .blank("v2", "10.00")
            .addon("v1", SupplierFeeTypes.ORDER_WITH_LABEL, "0.30", "0.00");
    List<SupplierCostLine> lines =
        List.of(
            usLine("l1", "PK1", 1),
            line(
                "l2",
                "PK1",
                "v2",
                1,
                ShippingMethod.STANDARD,
                "US",
                SupplierCostServices.NONE,
                "0"));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices, NO_TAX));

    assertThat(rows.get("l1").labelFee()).isEqualByComparingTo("0.30");
    assertThat(rows.get("l2").labelFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void thuếNhậpKhẩuCộngVàoCộtShip_khôngVàoCộtTax() {
    FakeSupplierPrices prices = new FakeSupplierPrices().blank("v1", "10.00");
    // Tầng điều phối đã chốt 3.50 cho package (gắn vào 1 dòng); dòng còn lại của package = 0.
    List<SupplierCostLine> lines =
        List.of(
            line(
                "l1",
                "PK1",
                "v1",
                1,
                ShippingMethod.STANDARD,
                "US",
                SupplierCostServices.NONE,
                "3.50"),
            usLine("l2", "PK1", 1));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices, NO_TAX));

    assertThat(rows.get("l1").shippingFee()).isEqualByComparingTo("3.50");
    assertThat(rows.get("l1").taxCost()).isEqualByComparingTo("0.00");
    assertThat(rows.get("l1").total()).isEqualByComparingTo("14.00"); // 10 + 3.50 + 0.50 nhãn
    assertThat(rows.get("l2").shippingFee()).isEqualByComparingTo("0.00");
    assertThat(rows.get("l2").total()).isEqualByComparingTo("10.00");
  }

  @Test
  void khôngThuVat_dùĐơnShipVàoEu() {
    FakeSupplierPrices prices = new FakeSupplierPrices().zone("WW").blank("v1", "10.00");
    SupplierCostLine deLine =
        line(
            "l1",
            "PK1",
            "v1",
            1,
            ShippingMethod.STANDARD,
            "Germany",
            SupplierCostServices.NONE,
            "0");
    SupplierTaxOrderInfo euOrder =
        new SupplierTaxOrderInfo(new BigDecimal("0.19"), true, false, false);

    SupplierCostLineResult r = calc.calculate(List.of(deLine), prices, euOrder).get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("10.00");
  }

  @Test
  void dòngThiếuGiáPhôi_khôngNhétPhíNhãnHayThuếNhậpKhẩuVàoĐó() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(
                    line(
                        "l1",
                        "PK1",
                        "v-unknown",
                        1,
                        ShippingMethod.STANDARD,
                        "US",
                        SupplierCostServices.NONE,
                        "3.50")),
                new FakeSupplierPrices(),
                NO_TAX)
            .get(0);

    assertThat(r.priced()).isFalse();
    assertThat(r.shippingFee()).isEqualByComparingTo("0");
    assertThat(r.labelFee()).isEqualByComparingTo("0");
    assertThat(r.total()).isEqualByComparingTo("0");
  }
}
