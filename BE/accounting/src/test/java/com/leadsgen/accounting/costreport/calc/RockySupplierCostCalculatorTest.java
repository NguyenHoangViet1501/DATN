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
 * Rocky: công thức chuẩn (base ra base, ship ra ship, label ra label), ship theo từng NƯỚC, CHƯA
 * tính thuế. Tag {@code Rocky} và {@code Rocky UK} dùng chung một luật.
 */
class RockySupplierCostCalculatorTest {

  private static final SupplierTaxOrderInfo NO_TAX = SupplierTaxOrderInfo.noTax();
  private static final LocalDateTime PAID_AT = LocalDateTime.of(2026, 8, 1, 0, 0);

  private final RockySupplierCostCalculator calc = new RockySupplierCostCalculator();

  private static SupplierCostLine line(
      String key,
      String shipmentKey,
      int qty,
      String country,
      SupplierCostServices services,
      String importSurcharge) {
    return new SupplierCostLine(
        key,
        "OD1",
        "PK1",
        shipmentKey,
        "v1",
        "loc-rocky",
        qty,
        new SupplierCostSides(1, 1, 0),
        services,
        country,
        null,
        ShippingMethod.STANDARD,
        new SupplierTaxLineInfo(
            PAID_AT, false, true, false, true, new BigDecimal(importSurcharge)));
  }

  private static Map<String, SupplierCostLineResult> byKey(List<SupplierCostLineResult> rows) {
    return rows.stream()
        .collect(Collectors.toMap(SupplierCostLineResult::lineKey, Function.identity()));
  }

  @Test
  void haiTagCùngMộtLuật() {
    assertThat(calc.workshopTag()).isEqualTo("Rocky");
    assertThat(new RockyUkSupplierCostCalculator().workshopTag()).isEqualTo("Rocky UK");
    // Cùng xưởng → cùng công thức, không được lệch nhau.
    assertThat(new RockyUkSupplierCostCalculator()).isInstanceOf(RockySupplierCostCalculator.class);
  }

  @Test
  void baseGồmPhôiVàMọiMặtIn_nhânQty() {
    // Phôi 3.54 + front 1.00 + back 1.00 = 5.54 → ×2 = 11.08.
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("C_PL")
            .blank("v1", "3.54")
            .print("v1", SupplierFeeTypes.FRONT_PRINT, "1.00");

    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "G|SG1", 2, "Poland", SupplierCostServices.NONE, "0")),
                prices,
                NO_TAX)
            .get(0);

    assertThat(r.printFee()).isEqualByComparingTo("2.00");
    assertThat(r.baseCost()).isEqualByComparingTo("11.08");
    assertThat(r.total()).isEqualByComparingTo("11.08");
  }

  @Test
  void shipTheoĐúngNướcCủaĐơn_thuMộtLầnMỗiShipment() {
    // Bảng giá khai C_PL 4.38/0.15 → dòng first 4.38 + 0.15×(qty−1), dòng sau adding×qty.
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("C_PL")
            .blank("v1", "3.54")
            .ship("v1", ShippingMethod.STANDARD, "C_PL", "4.38", "0.15");
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "G|SG1", 1, "Poland", SupplierCostServices.NONE, "0"),
            line("l2", "G|SG1", 1, "Poland", SupplierCostServices.NONE, "0"));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices, NO_TAX));

    assertThat(rows.get("l1").shippingFee()).isEqualByComparingTo("4.38");
    assertThat(rows.get("l2").shippingFee()).isEqualByComparingTo("0.15");
  }

  @Test
  void nướcBảngGiáKhôngKhai_shipBằngKhông() {
    // Đơn đi nước không có cột giá (zone C_XX) → tra không ra → 0, KHÔNG fallback sang nước khác.
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("C_XX")
            .blank("v1", "3.54")
            .ship("v1", ShippingMethod.STANDARD, "C_PL", "4.38", "0.15");

    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "G|SG1", 1, "Norway", SupplierCostServices.NONE, "0")),
                prices,
                NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("3.54");
  }

  @Test
  void labelThuTheoShipmentKhiReportBậtDịchVụ() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("C_PL")
            .blank("v1", "3.54")
            .addon("v1", SupplierFeeTypes.ORDER_WITH_LABEL, "0.50", "0.25");
    SupplierCostLine withLabel =
        line("l1", "G|SG1", 2, "Poland", new SupplierCostServices(false, true, false), "0");

    SupplierCostLineResult r = calc.calculate(List.of(withLabel), prices, NO_TAX).get(0);

    assertThat(r.labelFee()).isEqualByComparingTo("0.75"); // 0.50 + 0.25×(2−1)
  }

  @Test
  void chưaTínhThuế_kểCảĐơnEuVàThuếNhậpKhẩuĐãGắnSẵn() {
    FakeSupplierPrices prices = new FakeSupplierPrices().zone("C_DE").blank("v1", "10.00");
    // Đơn EU, xưởng ở UK, report ghi có thuế, tầng điều phối còn gắn 3.50 thuế nhập khẩu →
    // tất cả vẫn ra tax 0 vì nghiệp vụ chưa chốt thuế cho xưởng này.
    SupplierCostLine deLine = line("l1", "G|SG1", 1, "Germany", SupplierCostServices.NONE, "3.50");
    SupplierTaxOrderInfo euOrder =
        new SupplierTaxOrderInfo(new BigDecimal("0.19"), true, false, false);

    SupplierCostLineResult r = calc.calculate(List.of(deLine), prices, euOrder).get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("10.00");
  }

  @Test
  void thiếuGiáPhôi_đánhDấuKhôngTínhĐược() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "G|SG1", 1, "Poland", SupplierCostServices.NONE, "0")),
                new FakeSupplierPrices(),
                NO_TAX)
            .get(0);

    assertThat(r.priced()).isFalse();
    assertThat(r.missingReason()).contains("giá trả sup");
  }
}
