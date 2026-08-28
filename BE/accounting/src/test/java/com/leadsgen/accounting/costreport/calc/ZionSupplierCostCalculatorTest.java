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
 * Zion (tag Zion / AnPrints): base ra base · ship ra ship (bảng giá khai STANDARD + EXPRESS cho
 * zone US, còn lại 0) · label ra CỘT LABEL · KHÔNG tính thuế. Số theo bảng giá thật: in {@code
 * 2.50} mỗi mặt, sleeve {@code 2.00}, ship {@code 4.60 / 2.30} và {@code 7.60 / 2.80}, label {@code
 * 0.40 / 0.00}.
 */
class ZionSupplierCostCalculatorTest {

  private static final SupplierTaxOrderInfo NO_TAX = SupplierTaxOrderInfo.noTax();
  private static final LocalDateTime PAID_AT = LocalDateTime.of(2026, 8, 1, 0, 0);

  private final ZionSupplierCostCalculator calc = new ZionSupplierCostCalculator();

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
        "loc-anprints",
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

  private static FakeSupplierPrices prices() {
    return new FakeSupplierPrices()
        .zone("US")
        .blank("v1", "3.00")
        .print("v1", SupplierFeeTypes.FRONT_PRINT, "2.50")
        .print("v1", SupplierFeeTypes.BACK_PRINT, "2.50")
        .print("v1", SupplierFeeTypes.SLEEVE_PRINT, "2.00")
        .ship("v1", ShippingMethod.STANDARD, "US", "4.60", "2.30")
        .ship("v1", ShippingMethod.EXPRESS, "US", "7.60", "2.80")
        .addon("v1", SupplierFeeTypes.ORDER_WITH_LABEL, "0.40", "0.00");
  }

  @Test
  void tagLàZion() {
    assertThat(calc.workshopTag()).isEqualTo("Zion");
  }

  @Test
  void baseRaBase_shipRaShip_labelRaLabel_khôngThuThuế() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "v1", 2, ShippingMethod.STANDARD, "US", "0")),
                prices(),
                NO_TAX)
            .get(0);

    assertThat(r.printFee()).isEqualByComparingTo("2.50");
    assertThat(r.baseCost()).isEqualByComparingTo("11.00"); // (3.00 + 2.50) × 2
    assertThat(r.shippingFee()).isEqualByComparingTo("6.90"); // first 4.60 + adding 2.30
    assertThat(r.labelFee()).isEqualByComparingTo("0.40"); // 1 lần / package
    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    // Tổng tự tính = cộng đúng 4 cột — đây là số duy nhất đem so với Total amount của invoice.
    assertThat(r.total()).isEqualByComparingTo("18.30");
  }

  /** In 2 mặt + 1 mặt phụ: phôi trần nên MỌI mặt đều tính phí. */
  @Test
  void inNhiềuMặt_tínhPhíTừngMặtTheoĐúngLoại() {
    SupplierCostLine manySides =
        new SupplierCostLine(
            "l1",
            "OD1",
            "PK1",
            "G|PK1",
            "v1",
            "loc-anprints",
            1,
            new SupplierCostSides(1, 1, 1),
            SupplierCostServices.NONE,
            "US",
            null,
            ShippingMethod.STANDARD,
            new SupplierTaxLineInfo(PAID_AT, false, false, false, true, BigDecimal.ZERO));

    SupplierCostLineResult r = calc.calculate(List.of(manySides), prices(), NO_TAX).get(0);

    assertThat(r.printFee()).isEqualByComparingTo("7.00"); // 2.50 + 2.50 + 2.00
    assertThat(r.baseCost()).isEqualByComparingTo("10.00");
  }

  @Test
  void shipExpress_dùngGiáExpress() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "v1", 1, ShippingMethod.EXPRESS, "US", "0")),
                prices(),
                NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("7.60");
  }

  @Test
  void shipThuMộtLầnMỗiShipment() {
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "PK1", "v1", 1, ShippingMethod.STANDARD, "US", "0"),
            line("l2", "PK1", "v1", 1, ShippingMethod.STANDARD, "US", "0"));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices(), NO_TAX));

    assertThat(rows.get("l1").shippingFee()).isEqualByComparingTo("4.60");
    assertThat(rows.get("l2").shippingFee()).isEqualByComparingTo("2.30");
  }

  @Test
  void zoneKhôngKhaiGiá_thìShipBằngKhông() {
    // Bảng giá chỉ khai zone US → đơn ngoài US ra 0, KHÔNG fallback sang giá US.
    FakeSupplierPrices ww = prices().zone("WW");

    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "v1", 1, ShippingMethod.STANDARD, "Germany", "0")),
                ww,
                NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
    assertThat(r.baseCost()).isEqualByComparingTo("5.50");
  }

  @Test
  void giáLabelThuMộtLầnMỗiPackage_khôngNhânQty() {
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "PK1", "v1", 3, ShippingMethod.STANDARD, "US", "0"),
            line("l2", "PK1", "v1", 1, ShippingMethod.STANDARD, "US", "0"),
            line("l3", "PK2", "v1", 1, ShippingMethod.STANDARD, "US", "0"));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices(), NO_TAX));

    assertThat(rows.get("l1").labelFee()).isEqualByComparingTo("0.40");
    assertThat(rows.get("l2").labelFee()).isEqualByComparingTo("0.00");
    assertThat(rows.get("l3").labelFee()).isEqualByComparingTo("0.40");
  }

  @Test
  void skuKhôngKhaiGiáLabel_thìCộtLabelBằngKhông() {
    FakeSupplierPrices noLabel =
        new FakeSupplierPrices()
            .zone("US")
            .blank("v1", "3.00")
            .print("v1", SupplierFeeTypes.FRONT_PRINT, "2.50")
            .ship("v1", ShippingMethod.STANDARD, "US", "4.60", "2.30");

    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "v1", 1, ShippingMethod.STANDARD, "US", "0")),
                noLabel,
                NO_TAX)
            .get(0);

    assertThat(r.labelFee()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("10.10");
  }

  /** Xưởng ở Mỹ: không VAT/IOSS, và thuế nhập khẩu tầng điều phối gắn sẵn cũng KHÔNG thu. */
  @Test
  void khôngThuThuế_kểCảĐơnEuVàThuếNhậpKhẩuĐãGắnSẵn() {
    SupplierTaxOrderInfo euOrder =
        new SupplierTaxOrderInfo(new BigDecimal("0.19"), true, false, false);
    SupplierCostLine deLine =
        line("l1", "PK1", "v1", 1, ShippingMethod.STANDARD, "Germany", "3.00");

    SupplierCostLineResult r = calc.calculate(List.of(deLine), prices().zone("WW"), euOrder).get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("5.90"); // base 5.50 + label 0.40, ship 0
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
