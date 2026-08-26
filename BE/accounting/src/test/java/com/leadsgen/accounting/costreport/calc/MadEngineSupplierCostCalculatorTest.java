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
 * Giá vốn Mad Engine: đúng khuôn công thức chuẩn như Matterhorn — base = (phôi + phí in) × qty +
 * priority, KHÔNG có ship (bảng giá không khai), có thuế theo luật đối soát doanh thu.
 *
 * <p>Chỉ kiểm những gì đặc trưng cho xưởng này (tag, ship 0, base/priority/label/tax của khuôn
 * chuẩn); các nhánh chi tiết của công thức chuẩn đã có {@link MatterhornSupplierCostCalculatorTest}
 * phủ, không nhân bản lại.
 */
class MadEngineSupplierCostCalculatorTest {

  private static final SupplierTaxOrderInfo NO_TAX = SupplierTaxOrderInfo.noTax();

  private final MadEngineSupplierCostCalculator calc = new MadEngineSupplierCostCalculator();

  /** Dòng cơ bản ở xưởng Mad Engine: 1 shipment, không dịch vụ, không thuế. */
  private static SupplierCostLine line(
      String key, String packageId, String variantId, int qty, SupplierCostServices services) {
    return new SupplierCostLine(
        key,
        "OD1",
        packageId,
        "G|SG1",
        variantId,
        "loc-madengine",
        qty,
        new SupplierCostSides(1, 0, 0),
        services,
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
  void tagLàGrand_khôngPhảiTênHiểnThịMadEngine() {
    // Tag lấy từ cột Location của bảng giá / locations.tag — mọi MadEngine con đều tag "Grand".
    assertThat(calc.workshopTag()).isEqualTo("Grand");
  }

  @Test
  void baseGồmPhôiVàMọiMặtIn_nhânQty_shipBằngKhông() {
    // Phôi 12.00 + front 3.00 + back 3.00 = 18.00 → ×2 = 36.00. Xưởng không khai giá ship → 0.
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .blank("v1", "12.00")
            .print("v1", SupplierFeeTypes.FRONT_PRINT, "3.00")
            .print("v1", SupplierFeeTypes.BACK_PRINT, "3.00");
    SupplierCostLine twoSides =
        new SupplierCostLine(
            "l1",
            "OD1",
            "PK1",
            "G|SG1",
            "v1",
            "loc-madengine",
            2,
            new SupplierCostSides(1, 1, 0),
            SupplierCostServices.NONE,
            "US",
            null,
            ShippingMethod.STANDARD,
            SupplierTaxLineInfo.none());

    SupplierCostLineResult r = calc.calculate(List.of(twoSides), prices, NO_TAX).get(0);

    assertThat(r.priced()).isTrue();
    assertThat(r.printFee()).isEqualByComparingTo("6.00");
    assertThat(r.baseCost()).isEqualByComparingTo("36.00");
    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("36.00");
  }

  @Test
  void priorityNằmTrongBase_vàThuTheoPackage() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .blank("v1", "10.00")
            .addon("v1", SupplierFeeTypes.PRIORITY, "0.50", "0.25");
    // 2 dòng CÙNG package → first 1 lần: 0.50 + 0.25 (không phải 0.50 × 2).
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "PK1", "v1", 1, new SupplierCostServices(true, false, false)),
            line("l2", "PK1", "v1", 1, new SupplierCostServices(true, false, false)));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices, NO_TAX));

    assertThat(rows.get("l1").priorityFee()).isEqualByComparingTo("0.50");
    assertThat(rows.get("l1").baseCost()).isEqualByComparingTo("10.50");
    assertThat(rows.get("l2").priorityFee()).isEqualByComparingTo("0.25");
    assertThat(rows.get("l2").labelFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void labelThuMộtLầnMỗiShipment_khiReportBậtDịchVụ() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .blank("v1", "10.00")
            .addon("v1", SupplierFeeTypes.ORDER_WITH_LABEL, "0.50", "0.25");
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "PK1", "v1", 1, new SupplierCostServices(false, true, false)),
            line("l2", "PK1", "v1", 1, new SupplierCostServices(false, true, false)));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices, NO_TAX));

    assertThat(rows.get("l1").labelFee()).isEqualByComparingTo("0.50");
    assertThat(rows.get("l2").labelFee()).isEqualByComparingTo("0.25");
  }

  @Test
  void thuếTínhTrênBase_khôngCóShipĐểCộngVàoCănThuế() {
    // Đơn EU, xưởng ngoài EU → nhánh IOSS, không có số IOSS nên vẫn thu VAT trên base (ship = 0).
    FakeSupplierPrices prices = new FakeSupplierPrices().blank("v1", "10.00");
    SupplierCostLine deLine =
        new SupplierCostLine(
            "l1",
            "OD1",
            "PK1",
            "G|SG1",
            "v1",
            "loc-madengine",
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

    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
    assertThat(r.taxCost()).isEqualByComparingTo("1.90"); // 19% × 10.00
    assertThat(r.total()).isEqualByComparingTo("11.90");
  }

  @Test
  void thiếuGiáPhôi_đánhDấuKhôngTínhĐượcChứKhôngTínhBằngKhông() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "v-unknown", 1, SupplierCostServices.NONE)),
                new FakeSupplierPrices(),
                NO_TAX)
            .get(0);

    assertThat(r.priced()).isFalse();
    assertThat(r.missingReason()).contains("giá trả sup");
  }
}
