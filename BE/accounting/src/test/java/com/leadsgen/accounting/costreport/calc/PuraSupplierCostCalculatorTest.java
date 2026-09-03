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
 * One Print (tag Pura, xưởng EU): base ra base · ship ra ship theo 3 nhóm nước EU · label ra CỘT
 * LABEL · KHÔNG tính thuế.
 *
 * <p>Số theo bảng giá thật: blank 8.50 (sweatshirt) / 14.75 (hoodie), {@code FRONT_PRINT} 4.00, ship
 * {@code C_DE_FR_GB} 4.99/2.99 · {@code C_AT_BE_DK_ES_IE_IT_SE} 8.49/3.99 · Rest of EU 10.99/5.99;
 * label {@code 0.30 / 0.00} chỉ ở SKU đuôi {@code EL}.
 */
class PuraSupplierCostCalculatorTest {

  private static final SupplierTaxOrderInfo NO_TAX = SupplierTaxOrderInfo.noTax();
  private static final LocalDateTime PAID_AT = LocalDateTime.of(2026, 8, 1, 0, 0);
  private static final String REST_OF_EU = "C_BG_CY_CZ_EE_FI_GR_HR_HU_LT_LU_LV_NL_PL_PT_RO_SI_SK";

  private final PuraSupplierCostCalculator calc = new PuraSupplierCostCalculator();

  /** @param variantId {@code v-print} = nhóm "Printed in EU"; {@code v-label} = nhóm đuôi EL */
  private static SupplierCostLine line(
      String key, String packageId, String variantId, int qty, String country) {
    return new SupplierCostLine(
        key,
        "OD1",
        packageId,
        "G|" + packageId,
        variantId,
        "loc-one-print",
        qty,
        new SupplierCostSides(1, 0, 0),
        SupplierCostServices.NONE,
        country,
        null,
        ShippingMethod.STANDARD,
        new SupplierTaxLineInfo(PAID_AT, false, false, false, true, BigDecimal.ZERO));
  }

  private static Map<String, SupplierCostLineResult> byKey(List<SupplierCostLineResult> rows) {
    return rows.stream()
        .collect(Collectors.toMap(SupplierCostLineResult::lineKey, Function.identity()));
  }

  /** Bảng giá thật: 2 nhóm tách hẳn — nhóm in có ship, nhóm EL chỉ có label. */
  private static FakeSupplierPrices prices(String zone) {
    return new FakeSupplierPrices()
        .zone(zone)
        .blank("v-print", "8.50")
        .print("v-print", SupplierFeeTypes.FRONT_PRINT, "4.00")
        .ship("v-print", ShippingMethod.STANDARD, "C_DE_FR_GB", "4.99", "2.99")
        .ship("v-print", ShippingMethod.STANDARD, "C_AT_BE_DK_ES_IE_IT_SE", "8.49", "3.99")
        .ship("v-print", ShippingMethod.STANDARD, REST_OF_EU, "10.99", "5.99")
        .blank("v-label", "8.50")
        .print("v-label", SupplierFeeTypes.FRONT_PRINT, "4.00")
        .addon("v-label", SupplierFeeTypes.ORDER_WITH_LABEL, "0.30", "0.00");
  }

  @Test
  void tagLàPura() {
    assertThat(calc.workshopTag()).isEqualTo("Pura");
  }

  @Test
  void baseRaBase_shipRaShip_khôngThuThuế() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "v-print", 2, "Germany")), prices("C_DE_FR_GB"), NO_TAX)
            .get(0);

    assertThat(r.printFee()).isEqualByComparingTo("4.00");
    assertThat(r.baseCost()).isEqualByComparingTo("25.00"); // (8.50 + 4.00) × 2
    assertThat(r.shippingFee()).isEqualByComparingTo("7.98"); // 4.99 + 2.99
    assertThat(r.labelFee()).isEqualByComparingTo("0.00");
    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("32.98");
  }

  /** Ba nhóm nước EU, mỗi nhóm một giá — gồm nhóm "Rest of EU" 17 nước vừa đọc được. */
  @Test
  void mỗiNhómNướcMộtGiáShip() {
    assertThat(shipOf("C_DE_FR_GB")).isEqualByComparingTo("4.99");
    assertThat(shipOf("C_AT_BE_DK_ES_IE_IT_SE")).isEqualByComparingTo("8.49");
    assertThat(shipOf(REST_OF_EU)).isEqualByComparingTo("10.99");
  }

  private BigDecimal shipOf(String zone) {
    return calc.calculate(
            List.of(line("l1", "PK1", "v-print", 1, "Poland")), prices(zone), NO_TAX)
        .get(0)
        .shippingFee();
  }

  @Test
  void đơnNgoàiEu_shipBằngKhôngVìCộtUsWwToànNa() {
    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "PK1", "v-print", 1, "Brazil")), prices("WW"), NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
    assertThat(r.baseCost()).isEqualByComparingTo("12.50");
  }

  @Test
  void skuOrderWithLabel_giáLabelỞCộtLabel_khôngVàoBaseHayShip() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "v-label", 3, "Germany")), prices("C_DE_FR_GB"), NO_TAX)
            .get(0);

    assertThat(r.labelFee()).isEqualByComparingTo("0.30"); // 1 lần / package, không × qty
    assertThat(r.baseCost()).isEqualByComparingTo("37.50"); // (8.50 + 4.00) × 3
    assertThat(r.shippingFee()).isEqualByComparingTo("0.00"); // nhóm EL không khai giá ship
    assertThat(r.total()).isEqualByComparingTo("37.80");
  }

  @Test
  void giáLabelThuMộtLầnMỗiPackage() {
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "PK1", "v-label", 1, "Germany"),
            line("l2", "PK1", "v-label", 1, "Germany"),
            line("l3", "PK2", "v-label", 1, "Germany"));

    Map<String, SupplierCostLineResult> rows =
        byKey(calc.calculate(lines, prices("C_DE_FR_GB"), NO_TAX));

    assertThat(rows.get("l1").labelFee()).isEqualByComparingTo("0.30");
    assertThat(rows.get("l2").labelFee()).isEqualByComparingTo("0.00");
    assertThat(rows.get("l3").labelFee()).isEqualByComparingTo("0.30");
  }

  @Test
  void shipThuMộtLầnMỗiShipment() {
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "PK1", "v-print", 1, "Germany"), line("l2", "PK1", "v-print", 1, "Germany"));

    Map<String, SupplierCostLineResult> rows =
        byKey(calc.calculate(lines, prices("C_DE_FR_GB"), NO_TAX));

    assertThat(rows.get("l1").shippingFee()).isEqualByComparingTo("4.99");
    assertThat(rows.get("l2").shippingFee()).isEqualByComparingTo("2.99");
  }

  /** Xưởng ở EU nhưng nghiệp vụ chốt KHÔNG thu thuế — kể cả đơn EU và thuế nhập khẩu gắn sẵn. */
  @Test
  void khôngThuThuế_kểCảĐơnEuVàThuếNhậpKhẩuĐãGắnSẵn() {
    SupplierTaxOrderInfo euOrder =
        new SupplierTaxOrderInfo(new BigDecimal("0.19"), true, false, false);
    SupplierCostLine deLine =
        new SupplierCostLine(
            "l1",
            "OD1",
            "PK1",
            "G|PK1",
            "v-print",
            "loc-one-print",
            1,
            new SupplierCostSides(1, 0, 0),
            SupplierCostServices.NONE,
            "Germany",
            null,
            ShippingMethod.STANDARD,
            new SupplierTaxLineInfo(PAID_AT, true, false, false, true, new BigDecimal("3.00")));

    SupplierCostLineResult r =
        calc.calculate(List.of(deLine), prices("C_DE_FR_GB"), euOrder).get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("17.49"); // 12.50 + 4.99
  }

  @Test
  void thiếuGiáPhôi_đánhDấuKhôngTínhĐược() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "v-unknown", 1, "Germany")),
                prices("C_DE_FR_GB"),
                NO_TAX)
            .get(0);

    assertThat(r.priced()).isFalse();
    assertThat(r.missingReason()).contains("giá trả sup");
  }
}
