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
 * Giá vốn Swift POD (tag {@code Denali}) — khác Matterhorn ở chỗ xưởng CÓ khai giá ship, và đơn
 * ship vào EU chịu thuế nhập khẩu (suất lấy từ bảng Quản lý thuế nhập khẩu).
 */
class SwiftPodSupplierCostCalculatorTest {

  /** Mốc payment sau 10/7/2026 → công thức thuế mới: base VAT có cộng thuế nhập khẩu. */
  private static final LocalDateTime PAID_AT = LocalDateTime.of(2026, 8, 1, 10, 0);

  private final SwiftPodSupplierCostCalculator calc = new SwiftPodSupplierCostCalculator();

  @Test
  void tagLàDenali_khôngPhảiTênHiểnThịSwiftPod() {
    assertThat(calc.workshopTag()).isEqualTo("Denali");
  }

  @Test
  void shipTínhTheoMethodVàZone_thuMộtLầnMỗiShipment() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("US")
            .blank("v1", "5.00")
            .ship("v1", ShippingMethod.STANDARD, "US", "4.32", "1.50");

    // 1 shipment, 2 dòng: dòng "first" ăn 4.32, dòng còn lại 1.50 × qty.
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "PK1", "G|SG1", 1, ShippingMethod.STANDARD),
            line("l2", "PK1", "G|SG1", 2, ShippingMethod.STANDARD));

    Map<String, SupplierCostLineResult> byKey = byKey(calc.calculate(lines, prices, NO_TAX));

    assertThat(byKey.get("l1").shippingFee()).isEqualByComparingTo("4.32");
    assertThat(byKey.get("l2").shippingFee()).isEqualByComparingTo("3.00");
  }

  @Test
  void mỗiShipmentThuPhíShipRiêng() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("US")
            .blank("v1", "5.00")
            .ship("v1", ShippingMethod.STANDARD, "US", "4.32", "1.50");

    List<SupplierCostLine> lines =
        List.of(
            line("l1", "PK1", "G|SG1", 1, ShippingMethod.STANDARD),
            line("l2", "PK2", "G|SG2", 1, ShippingMethod.STANDARD));

    Map<String, SupplierCostLineResult> byKey = byKey(calc.calculate(lines, prices, NO_TAX));

    assertThat(byKey.get("l1").shippingFee()).isEqualByComparingTo("4.32");
    assertThat(byKey.get("l2").shippingFee()).isEqualByComparingTo("4.32");
  }

  @Test
  void đơnNgoàiUsDùngZoneWw_giáShipKhácĐơnUs() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("WW")
            .blank("v1", "5.00")
            .ship("v1", ShippingMethod.STANDARD, "US", "4.32", "1.50")
            .ship("v1", ShippingMethod.STANDARD, "WW", "7.02", "2.00");

    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "G|SG1", 1, ShippingMethod.STANDARD)), prices, NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("7.02");
  }

  @Test
  void zoneWwChỉCóStandard_methodKhácTínhShipBằngKhông() {
    // QUY TẮC NGHIỆP VỤ (đã chốt), không phải thiếu dữ liệu: Denali chỉ khai EXPRESS /
    // PRIORITY_EXPRESS cho US và US_STATE. Đơn ngoài US dùng 2 method này → ship = 0. KHÔNG được
    // fallback sang giá STANDARD hay giá zone US, sẽ tính thừa tiền ship.
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("WW")
            .blank("v1", "5.00")
            .ship("v1", ShippingMethod.EXPRESS, "US", "9.17", "3.00");

    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "G|SG1", 1, ShippingMethod.EXPRESS)), prices, NO_TAX)
            .get(0);

    assertThat(r.priced()).isTrue();
    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void đơnEuCóThuếSuất_xưởngNàyVẫnKhôngThuVat() {
    // Xưởng KHÔNG chịu thuế: dù đơn ship vào EU, có thuế suất 20% và report bật cờ có thuế.
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("WW")
            .blank("v1", "5.00")
            .ship("v1", ShippingMethod.STANDARD, "WW", "7.00", "2.00");
    SupplierTaxOrderInfo euOrder =
        new SupplierTaxOrderInfo(new BigDecimal("0.20"), true, false, false);
    SupplierCostLine line =
        lineWithTax("l1", new SupplierTaxLineInfo(PAID_AT, false, false, false, true, null));

    SupplierCostLineResult r = calc.calculate(List.of(line), prices, euOrder).get(0);

    assertThat(r.baseCost()).isEqualByComparingTo("5.00");
    assertThat(r.shippingFee()).isEqualByComparingTo("7.00");
    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("12.00");
  }

  @Test
  void thuếNhậpKhẩuTầngĐiềuPhốiGắnVàoDòng_xưởngNàyVẫnBỏQua() {
    // Thuế nhập khẩu tính cho CẢ ĐƠN nên vẫn được gắn vào dòng; công thức của xưởng phải bỏ nó đi,
    // không thì cột tax lại có tiền dù xưởng không thu.
    FakeSupplierPrices prices = new FakeSupplierPrices().zone("WW").blank("v1", "5.00");
    SupplierTaxOrderInfo euOrder =
        new SupplierTaxOrderInfo(new BigDecimal("0.20"), true, false, false);
    SupplierCostLine line =
        lineWithTax(
            "l1",
            new SupplierTaxLineInfo(PAID_AT, false, false, false, true, new BigDecimal("3.00")));

    SupplierCostLineResult r = calc.calculate(List.of(line), prices, euOrder).get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("5.00");
  }

  @Test
  void đơnUsKhôngThuếSuất_khôngCóVatDùBậtCờThuếỞReport() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("US")
            .blank("v1", "5.00")
            .ship("v1", ShippingMethod.STANDARD, "US", "4.32", "1.50");
    SupplierCostLine line =
        lineWithTax("l1", new SupplierTaxLineInfo(PAID_AT, false, false, false, true, null));

    SupplierCostLineResult r = calc.calculate(List.of(line), prices, NO_TAX).get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("9.32");
  }

  @Test
  void priorityVàoCộtLabelChứKhôngCộngVàoBase() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("US")
            .blank("v1", "5.00")
            .print("v1", SupplierFeeTypes.FRONT_PRINT, "2.00")
            .addon("v1", SupplierFeeTypes.PRIORITY, "0.50", "0.25");

    SupplierCostLine withPriority =
        new SupplierCostLine(
            "l1",
            "OD1",
            "PK1",
            "G|SG1",
            "v1",
            "loc-swiftpod",
            2,
            new SupplierCostSides(1, 0, 0),
            new SupplierCostServices(true, false, false),
            "US",
            null,
            ShippingMethod.STANDARD,
            SupplierTaxLineInfo.none());

    SupplierCostLineResult r = calc.calculate(List.of(withPriority), prices, NO_TAX).get(0);

    // Phí in vẫn như công thức chuẩn: base = (5.00 + 2.00) × 2 = 14.00, KHÔNG cộng priority.
    assertThat(r.printFee()).isEqualByComparingTo("2.00");
    assertThat(r.baseCost()).isEqualByComparingTo("14.00");
    // Priority thu theo package (0.50 first + 0.25 adding) nhưng nằm ở cột label.
    assertThat(r.priorityFee()).isEqualByComparingTo("0.75");
    assertThat(r.labelFee()).isEqualByComparingTo("0.75");
    // Đổi cột không đổi tổng của dòng.
    assertThat(r.total()).isEqualByComparingTo("14.75");
  }

  private static final SupplierTaxOrderInfo NO_TAX = SupplierTaxOrderInfo.noTax();

  private static SupplierCostLine line(
      String key, String packageId, String shipmentKey, int qty, ShippingMethod method) {
    return new SupplierCostLine(
        key,
        "OD1",
        packageId,
        shipmentKey,
        "v1",
        "loc-swiftpod",
        qty,
        new SupplierCostSides(0, 0, 0),
        SupplierCostServices.NONE,
        "US",
        null,
        method,
        SupplierTaxLineInfo.none());
  }

  private static SupplierCostLine lineWithTax(String key, SupplierTaxLineInfo tax) {
    return new SupplierCostLine(
        key,
        "OD1",
        "PK1",
        "G|SG1",
        "v1",
        "loc-swiftpod",
        1,
        new SupplierCostSides(0, 0, 0),
        SupplierCostServices.NONE,
        "France",
        null,
        ShippingMethod.STANDARD,
        tax);
  }

  private static Map<String, SupplierCostLineResult> byKey(List<SupplierCostLineResult> rows) {
    return rows.stream()
        .collect(Collectors.toMap(SupplierCostLineResult::lineKey, Function.identity()));
  }

  @Test
  void skuOrderWithLabel_thu050MỗiPackageCộng025MỗiItem() {
    // Khớp số xưởng thực tính kỳ SW 10-16.08: qty 1 → 0.75.
    FakeSupplierPrices prices = labelPrices();

    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "G|SG1", 1, ShippingMethod.STANDARD)), prices, NO_TAX)
            .get(0);

    assertThat(r.labelFee()).isEqualByComparingTo("0.75");
  }

  @Test
  void phụPhí025NhânTheoQuantity() {
    FakeSupplierPrices prices = labelPrices();

    // Số thật của xưởng: qty 2 → 1.00, qty 3 → 1.25, qty 4 → 1.50.
    assertThat(labelFeeOfSingleLine(prices, 2)).isEqualByComparingTo("1.00");
    assertThat(labelFeeOfSingleLine(prices, 3)).isEqualByComparingTo("1.25");
    assertThat(labelFeeOfSingleLine(prices, 4)).isEqualByComparingTo("1.50");
  }

  @Test
  void giáLabelThuMộtLầnMỗiPackage_cònPhụPhíThìMọiDòngĐềuCó() {
    FakeSupplierPrices prices = labelPrices();

    Map<String, SupplierCostLineResult> byKey =
        byKey(
            calc.calculate(
                List.of(
                    line("l1", "PK1", "G|SG1", 2, ShippingMethod.STANDARD),
                    line("l2", "PK1", "G|SG1", 1, ShippingMethod.STANDARD)),
                prices,
                NO_TAX));

    // Tổng package = 0.50 + 0.25×3 = 1.25: dòng đầu 0.50 + 0.50, dòng sau chỉ 0.25.
    assertThat(byKey.get("l1").labelFee()).isEqualByComparingTo("1.00");
    assertThat(byKey.get("l2").labelFee()).isEqualByComparingTo("0.25");
  }

  @Test
  void mỗiPackageThuLạiGiáLabel() {
    FakeSupplierPrices prices = labelPrices();

    Map<String, SupplierCostLineResult> byKey =
        byKey(
            calc.calculate(
                List.of(
                    line("l1", "PK1", "G|SG1", 1, ShippingMethod.STANDARD),
                    line("l2", "PK2", "G|SG1", 1, ShippingMethod.STANDARD)),
                prices,
                NO_TAX));

    assertThat(byKey.get("l1").labelFee()).isEqualByComparingTo("0.75");
    assertThat(byKey.get("l2").labelFee()).isEqualByComparingTo("0.75");
  }

  @Test
  void skuThường_khôngThuLabelCũngKhôngThuPhụPhí() {
    // Bảng giá không khai ORDER_WITH_LABEL cho variant này → cả 2 khoản đều 0, kể cả report bật cờ.
    FakeSupplierPrices prices = new FakeSupplierPrices().zone("US").blank("v1", "5.00");
    SupplierCostLine withLabelFlag =
        lineWithServices("l1", "PK1", 3, new SupplierCostServices(false, true, false));

    SupplierCostLineResult r = calc.calculate(List.of(withLabelFlag), prices, NO_TAX).get(0);

    assertThat(r.labelFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void proactiveTrackingKhôngCònẢnhHưởng_vìBảngGiáĐểTrống() {
    FakeSupplierPrices prices = new FakeSupplierPrices().zone("US").blank("v1", "5.00");
    SupplierCostLine withProactive =
        lineWithServices("l1", "PK1", 4, new SupplierCostServices(false, false, true));

    SupplierCostLineResult r = calc.calculate(List.of(withProactive), prices, NO_TAX).get(0);

    assertThat(r.proactiveFee()).isEqualByComparingTo("0.00");
    assertThat(r.labelFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void labelCộngVàoTổngGiáVốn() {
    FakeSupplierPrices prices = labelPrices();

    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "G|SG1", 1, ShippingMethod.STANDARD)), prices, NO_TAX)
            .get(0);

    // base 5.00 + ship 0 (không khai giá ship trong test này) + label 0.75
    assertThat(r.total()).isEqualByComparingTo("5.75");
  }

  private static FakeSupplierPrices labelPrices() {
    return new FakeSupplierPrices()
        .zone("US")
        .blank("v1", "5.00")
        .addon("v1", SupplierFeeTypes.ORDER_WITH_LABEL, "0.50", "0.00");
  }

  private BigDecimal labelFeeOfSingleLine(FakeSupplierPrices prices, int qty) {
    return calc.calculate(
            List.of(line("l" + qty, "PK" + qty, "G|SG" + qty, qty, ShippingMethod.STANDARD)),
            prices,
            NO_TAX)
        .get(0)
        .labelFee();
  }

  private static SupplierCostLine lineWithServices(
      String key, String packageId, int qty, SupplierCostServices services) {
    return new SupplierCostLine(
        key,
        "OD1",
        packageId,
        "G|SG1",
        "v1",
        "loc-swiftpod",
        qty,
        new SupplierCostSides(0, 0, 0),
        services,
        "US",
        null,
        ShippingMethod.STANDARD,
        SupplierTaxLineInfo.none());
  }
}
