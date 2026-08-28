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
 * Snapfox (tag Sierra): base ra base · ship ra ship (bảng giá chỉ khai {@code PRIORITY_EXPRESS ×
 * US}, còn lại 0) · label ra CỘT LABEL · KHÔNG tính thuế. Số theo bảng giá thật: ship {@code 45.00
 * / 2.75}, phụ phí Oversize {@code 1.85} và vùng in thêm Hood/Pouch Pocket {@code 2.00} (chưa vào
 * công thức).
 */
class SnapfoxSupplierCostCalculatorTest {

  private static final SupplierTaxOrderInfo NO_TAX = SupplierTaxOrderInfo.noTax();
  private static final LocalDateTime PAID_AT = LocalDateTime.of(2026, 8, 1, 0, 0);

  private final SnapfoxSupplierCostCalculator calc = new SnapfoxSupplierCostCalculator();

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
        "loc-snapfox",
        qty,
        new SupplierCostSides(1, 0, 0),
        SupplierCostServices.NONE,
        country,
        null,
        method,
        new SupplierTaxLineInfo(PAID_AT, false, false, false, true, new BigDecimal(surcharge)));
  }

  private static Map<String, SupplierCostLineResult> byKey(List<SupplierCostLineResult> rows) {
    return rows.stream()
        .collect(Collectors.toMap(SupplierCostLineResult::lineKey, Function.identity()));
  }

  /** v1 = nhóm "Decoration" (có giá ship); v2 = nhóm "Order With Label" (có giá label). */
  private static FakeSupplierPrices prices() {
    return new FakeSupplierPrices()
        .zone("US")
        .blank("v1", "1.20")
        .blank("v2", "1.20")
        .print("v1", SupplierFeeTypes.FRONT_PRINT, "3.00")
        .print("v1", SupplierFeeTypes.BACK_PRINT, "3.00")
        .print("v2", SupplierFeeTypes.FRONT_PRINT, "3.00")
        .ship("v1", ShippingMethod.PRIORITY_EXPRESS, "US", "45.00", "2.75")
        .addon("v2", SupplierFeeTypes.ORDER_WITH_LABEL, "0.30", "0.00");
  }

  @Test
  void tagLàSierra() {
    assertThat(calc.workshopTag()).isEqualTo("Sierra");
  }

  @Test
  void baseRaBase_shipRaShip_khôngThuThuế() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "v1", 2, ShippingMethod.PRIORITY_EXPRESS, "US", "0")),
                prices(),
                NO_TAX)
            .get(0);

    assertThat(r.printFee()).isEqualByComparingTo("3.00");
    assertThat(r.baseCost()).isEqualByComparingTo("8.40"); // (1.20 + 3.00) × 2
    assertThat(r.shippingFee()).isEqualByComparingTo("47.75"); // first 45.00 + adding 2.75
    assertThat(r.labelFee()).isEqualByComparingTo("0.00");
    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    // Tổng tự tính = cộng đúng 4 cột — đây là số duy nhất đem so với Total amount của invoice.
    assertThat(r.total()).isEqualByComparingTo("56.15");
  }

  /** In 2 mặt: phôi trần nên MỌI mặt đều tính phí (khác giá bán — tier đã gồm mặt đầu). */
  @Test
  void inHaiMặt_tínhPhíCảHaiMặt() {
    SupplierCostLine twoSides =
        new SupplierCostLine(
            "l1",
            "OD1",
            "PK1",
            "G|PK1",
            "v1",
            "loc-snapfox",
            1,
            new SupplierCostSides(1, 1, 0),
            SupplierCostServices.NONE,
            "US",
            null,
            ShippingMethod.PRIORITY_EXPRESS,
            new SupplierTaxLineInfo(PAID_AT, false, false, false, true, BigDecimal.ZERO));

    SupplierCostLineResult r = calc.calculate(List.of(twoSides), prices(), NO_TAX).get(0);

    assertThat(r.printFee()).isEqualByComparingTo("6.00");
    assertThat(r.baseCost()).isEqualByComparingTo("7.20"); // 1.20 + 3.00 + 3.00
  }

  @Test
  void shipThuMộtLầnMỗiShipment() {
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "PK1", "v1", 1, ShippingMethod.PRIORITY_EXPRESS, "US", "0"),
            line("l2", "PK1", "v1", 1, ShippingMethod.PRIORITY_EXPRESS, "US", "0"));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices(), NO_TAX));

    assertThat(rows.get("l1").shippingFee()).isEqualByComparingTo("45.00");
    assertThat(rows.get("l2").shippingFee()).isEqualByComparingTo("2.75");
  }

  @Test
  void methodKhôngKhaiGiá_thìShipBằngKhông() {
    // Bảng giá chỉ khai PRIORITY_EXPRESS; đơn ship STANDARD tra không ra → 0.
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "v1", 1, ShippingMethod.STANDARD, "US", "0")),
                prices(),
                NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
    assertThat(r.baseCost()).isEqualByComparingTo("4.20");
    assertThat(r.total()).isEqualByComparingTo("4.20");
  }

  @Test
  void zoneKhôngKhaiGiá_thìShipBằngKhông() {
    // Cột WW của bảng giá để "Na" hết → đơn ngoài US ra 0, KHÔNG fallback sang giá US.
    FakeSupplierPrices ww = prices().zone("WW");

    SupplierCostLineResult r =
        calc.calculate(
                List.of(
                    line("l1", "PK1", "v1", 1, ShippingMethod.PRIORITY_EXPRESS, "Germany", "0")),
                ww,
                NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void skuOrderWithLabel_giáLabelỞCộtLabel_khôngVàoBaseHayShip() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "v2", 3, ShippingMethod.PRIORITY_EXPRESS, "US", "0")),
                prices(),
                NO_TAX)
            .get(0);

    assertThat(r.labelFee()).isEqualByComparingTo("0.30"); // 1 lần / package, không × qty
    assertThat(r.baseCost()).isEqualByComparingTo("12.60"); // (1.20 + 3.00) × 3
    assertThat(r.shippingFee()).isEqualByComparingTo("0.00"); // nhóm này không khai giá ship
    assertThat(r.total()).isEqualByComparingTo("12.90");
  }

  @Test
  void giáLabelThuMộtLầnMỗiPackage() {
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "PK1", "v2", 1, ShippingMethod.PRIORITY_EXPRESS, "US", "0"),
            line("l2", "PK1", "v2", 1, ShippingMethod.PRIORITY_EXPRESS, "US", "0"),
            line("l3", "PK2", "v2", 1, ShippingMethod.PRIORITY_EXPRESS, "US", "0"));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices(), NO_TAX));

    assertThat(rows.get("l1").labelFee()).isEqualByComparingTo("0.30");
    assertThat(rows.get("l2").labelFee()).isEqualByComparingTo("0.00");
    assertThat(rows.get("l3").labelFee()).isEqualByComparingTo("0.30");
  }

  /** Xưởng ở Mỹ: không VAT/IOSS, và thuế nhập khẩu tầng điều phối gắn sẵn cũng KHÔNG thu. */
  @Test
  void khôngThuThuế_kểCảĐơnEuVàThuếNhậpKhẩuĐãGắnSẵn() {
    SupplierTaxOrderInfo euOrder =
        new SupplierTaxOrderInfo(new BigDecimal("0.19"), true, false, false);
    SupplierCostLine deLine =
        line("l1", "PK1", "v1", 1, ShippingMethod.PRIORITY_EXPRESS, "Germany", "3.00");

    SupplierCostLineResult r = calc.calculate(List.of(deLine), prices().zone("WW"), euOrder).get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("4.20");
  }

  /**
   * Phụ phí Oversize và vùng in thêm (Hood, Pouch Pocket) ĐÃ lưu ở bảng giá nhưng CHƯA vào công
   * thức — khoá hành vi hiện tại để lần sau bật lên là thấy test đỏ, không lặng lẽ đổi số.
   */
  @Test
  void phụPhíOversizeVàVùngInThêm_chưaVàoCôngThức() {
    FakeSupplierPrices prices =
        prices()
            .print("v1", "SURCHARGE_FRONT_OVERSIZE", "1.85")
            .print("v1", "SURCHARGE_BACK_OVERSIZE", "1.85")
            .print("v1", "HOOD", "2.00")
            .print("v1", "POUCH_POCKET", "2.00");

    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "v1", 1, ShippingMethod.PRIORITY_EXPRESS, "US", "0")),
                prices,
                NO_TAX)
            .get(0);

    assertThat(r.printFee()).isEqualByComparingTo("3.00");
    assertThat(r.baseCost()).isEqualByComparingTo("4.20");
  }

  @Test
  void thiếuGiáPhôi_đánhDấuKhôngTínhĐược() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(
                    line("l1", "PK1", "v-unknown", 1, ShippingMethod.PRIORITY_EXPRESS, "US", "0")),
                new FakeSupplierPrices(),
                NO_TAX)
            .get(0);

    assertThat(r.priced()).isFalse();
    assertThat(r.missingReason()).contains("giá trả sup");
  }
}
