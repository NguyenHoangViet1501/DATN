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
 * Kataprint (tag Yose): CHỈ thu base — không ship, không cột label, không thuế. Mỗi package cộng
 * thêm 1 khoản vào BASE: giá label của SKU order-with-label, hoặc {@code 0.05} nếu không phải.
 *
 * <p>Số theo bảng giá thật: blank 2.20–8.88, {@code FRONT/BACK PRINT} 2.00, {@code SLEEVE_PRINT}
 * 1.00, label {@code 0.05 / 0.00} khai cho 559/874 variant.
 */
class YoseSupplierCostCalculatorTest {

  private static final SupplierTaxOrderInfo NO_TAX = SupplierTaxOrderInfo.noTax();
  private static final LocalDateTime PAID_AT = LocalDateTime.of(2026, 8, 1, 0, 0);

  private final YoseSupplierCostCalculator calc = new YoseSupplierCostCalculator();

  /**
   * @param variantId {@code v-plain} = SKU thường; {@code v-label} = SKU order-with-label
   */
  private static SupplierCostLine line(
      String key, String packageId, String variantId, int qty, String country) {
    return line(key, packageId, variantId, qty, country, BigDecimal.ZERO);
  }

  private static SupplierCostLine line(
      String key,
      String packageId,
      String variantId,
      int qty,
      String country,
      BigDecimal surcharge) {
    return new SupplierCostLine(
        key,
        "OD1",
        packageId,
        "G|" + packageId,
        variantId,
        "loc-kataprint",
        qty,
        new SupplierCostSides(1, 0, 0),
        SupplierCostServices.NONE,
        country,
        null,
        ShippingMethod.STANDARD,
        new SupplierTaxLineInfo(PAID_AT, false, false, false, true, surcharge));
  }

  private static Map<String, SupplierCostLineResult> byKey(List<SupplierCostLineResult> rows) {
    return rows.stream()
        .collect(Collectors.toMap(SupplierCostLineResult::lineKey, Function.identity()));
  }

  /** Bảng giá thật: KHÔNG có giá ship; chỉ 1 nhóm SKU có giá label. */
  private static FakeSupplierPrices prices() {
    return new FakeSupplierPrices()
        .zone("US")
        .blank("v-plain", "2.20")
        .print("v-plain", SupplierFeeTypes.FRONT_PRINT, "2.00")
        .blank("v-label", "2.20")
        .print("v-label", SupplierFeeTypes.FRONT_PRINT, "2.00")
        .addon("v-label", SupplierFeeTypes.ORDER_WITH_LABEL, "0.05", "0.00");
  }

  @Test
  void tagLàYose() {
    assertThat(calc.workshopTag()).isEqualTo("Yose");
  }

  @Test
  void skuThường_baseCộng005VàKhôngCóShipLabelTax() {
    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "PK1", "v-plain", 2, "United States")), prices(), NO_TAX)
            .get(0);

    assertThat(r.printFee()).isEqualByComparingTo("2.00");
    // (2.20 + 2.00) × 2 = 8.40, cộng 0.05 phí nhãn ship.
    assertThat(r.baseCost()).isEqualByComparingTo("8.45");
    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
    assertThat(r.labelFee()).isEqualByComparingTo("0.00");
    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("8.45");
  }

  @Test
  void skuOrderWithLabel_cộngGiáLabelVàoBaseChứKhôngVàoCộtLabel() {
    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "PK1", "v-label", 3, "United States")), prices(), NO_TAX)
            .get(0);

    // (2.20 + 2.00) × 3 = 12.60, cộng 0.05 giá label (1 lần / package, không × qty).
    assertThat(r.baseCost()).isEqualByComparingTo("12.65");
    assertThat(r.labelFee()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("12.65");
  }

  /** Hai khoản LOẠI TRỪ nhau: package có SKU label thì KHÔNG bị thu thêm 0.05. */
  @Test
  void packageCóSkuLabel_khôngThuThêmPhíNhãnShip() {
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "PK1", "v-label", 1, "United States"),
            line("l2", "PK1", "v-plain", 1, "United States"));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices(), NO_TAX));

    // Cả package chỉ cộng 0.05 một lần (ở dòng có giá label), dòng còn lại base trơn.
    assertThat(rows.get("l1").baseCost()).isEqualByComparingTo("4.25"); // 4.20 + 0.05
    assertThat(rows.get("l2").baseCost()).isEqualByComparingTo("4.20");
  }

  @Test
  void mỗiPackageThuMộtLần_khôngNhânTheoDòng() {
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "PK1", "v-plain", 1, "United States"),
            line("l2", "PK1", "v-plain", 1, "United States"),
            line("l3", "PK2", "v-plain", 1, "United States"));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices(), NO_TAX));

    assertThat(rows.get("l1").baseCost()).isEqualByComparingTo("4.25"); // PK1 thu 1 lần
    assertThat(rows.get("l2").baseCost()).isEqualByComparingTo("4.20");
    assertThat(rows.get("l3").baseCost()).isEqualByComparingTo("4.25"); // PK2 thu lần riêng
  }

  /** Không lọc theo nước/method: đơn ngoài US vẫn thu phí nhãn ship. */
  @Test
  void đơnNgoàiUs_vẫnThuPhíNhãnShip() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "v-plain", 1, "Germany")), prices().zone("WW"), NO_TAX)
            .get(0);

    assertThat(r.baseCost()).isEqualByComparingTo("4.25");
    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void xưởngKhaiGiáShipVềSau_thìTínhNgay() {
    FakeSupplierPrices withShip =
        prices().ship("v-plain", ShippingMethod.STANDARD, "US", "3.00", "1.00");

    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "PK1", "v-plain", 1, "United States")), withShip, NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("3.00");
    assertThat(r.baseCost()).isEqualByComparingTo("4.25");
  }

  @Test
  void khôngThuThuế_kểCảĐơnEuVàThuếNhậpKhẩuĐãGắnSẵn() {
    SupplierTaxOrderInfo euOrder =
        new SupplierTaxOrderInfo(new BigDecimal("0.19"), true, false, false);

    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "v-plain", 1, "Germany", new BigDecimal("3.00"))),
                prices().zone("WW"),
                euOrder)
            .get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("4.25");
  }

  @Test
  void thiếuGiáPhôi_đánhDấuKhôngTínhĐược_khôngNhétPhụPhí() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "v-unknown", 1, "United States")), prices(), NO_TAX)
            .get(0);

    assertThat(r.priced()).isFalse();
    assertThat(r.missingReason()).contains("giá trả sup");
  }
}
