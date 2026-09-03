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
 * Giá vốn Gearment (tag {@code Vini}). Luật trùng khuôn Swift POD nhưng là NHÁNH RIÊNG — test này
 * cố ý không dùng chung với {@code SwiftPodSupplierCostCalculatorTest} để đổi luật xưởng này không
 * làm xanh/đỏ nhầm xưởng kia.
 */
class GearmentSupplierCostCalculatorTest {

  /** Mốc payment sau 10/7/2026 → nếu có tính thuế thì rơi vào công thức thuế mới. */
  private static final LocalDateTime PAID_AT = LocalDateTime.of(2026, 8, 1, 10, 0);

  private static final SupplierTaxOrderInfo NO_TAX = SupplierTaxOrderInfo.noTax();

  private final GearmentSupplierCostCalculator calc = new GearmentSupplierCostCalculator();

  @Test
  void tagLàVini_khôngPhảiTênHiểnThịGearment() {
    assertThat(calc.workshopTag()).isEqualTo("Vini");
  }

  // ----- Ship -----

  @Test
  void shipTínhTheoMethodVàZone_thuMộtLầnMỗiShipment() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("US")
            .blank("v1", "5.00")
            .ship("v1", ShippingMethod.STANDARD, "US", "10.99", "2.99");

    List<SupplierCostLine> lines =
        List.of(
            line("l1", "PK1", "G|SG1", 1, ShippingMethod.STANDARD),
            line("l2", "PK1", "G|SG1", 2, ShippingMethod.STANDARD));

    Map<String, SupplierCostLineResult> byKey = byKey(calc.calculate(lines, prices, NO_TAX));

    assertThat(byKey.get("l1").shippingFee()).isEqualByComparingTo("10.99");
    assertThat(byKey.get("l2").shippingFee()).isEqualByComparingTo("5.98");
  }

  @Test
  void economyLàMethodRiêng_khôngLấyGiáStandardThayThế() {
    // Bảng giá Gearment khai cả Economy lẫn Standard cho zone US, hai mức khác nhau.
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("US")
            .blank("v1", "5.00")
            .ship("v1", ShippingMethod.ECONOMY, "US", "5.99", "2.00")
            .ship("v1", ShippingMethod.STANDARD, "US", "10.99", "2.99");

    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "G|SG1", 1, ShippingMethod.ECONOMY)), prices, NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("5.99");
  }

  @Test
  void zoneWwChỉCóStandard_đơnQuốcTếDùngEconomyThìShipBằng0() {
    // ĐÚNG theo bảng giá: WW chỉ khai STANDARD. Không được fallback sang giá US hay giá Standard.
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("WW")
            .blank("v1", "5.00")
            .ship("v1", ShippingMethod.STANDARD, "WW", "11.00", "6.99")
            .ship("v1", ShippingMethod.ECONOMY, "US", "5.99", "2.00");

    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "G|SG1", 1, ShippingMethod.ECONOMY)), prices, NO_TAX)
            .get(0);

    assertThat(r.priced()).isTrue();
    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
  }

  // ----- Thuế: xưởng không thu -----

  @Test
  void đơnEuCóThuếSuất_xưởngNàyVẫnKhôngThuVat() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("WW")
            .blank("v1", "5.00")
            .ship("v1", ShippingMethod.STANDARD, "WW", "11.00", "6.99");
    SupplierTaxOrderInfo euOrder =
        new SupplierTaxOrderInfo(new BigDecimal("0.20"), true, false, false);
    SupplierCostLine line =
        lineWithTax("l1", new SupplierTaxLineInfo(PAID_AT, false, false, false, true, null));

    SupplierCostLineResult r = calc.calculate(List.of(line), prices, euOrder).get(0);

    assertThat(r.baseCost()).isEqualByComparingTo("5.00");
    assertThat(r.shippingFee()).isEqualByComparingTo("11.00");
    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("16.00");
  }

  @Test
  void thuếNhậpKhẩuTầngĐiềuPhốiGắnVàoDòng_xưởngNàyVẫnBỏQua() {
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

  // ----- Label -----

  @Test
  void skuOrderWithLabel_thuĐúng050MỗiPackage_khôngCóPhụPhíMỗiItem() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "G|SG1", 1, ShippingMethod.STANDARD)),
                labelPrices(),
                NO_TAX)
            .get(0);

    assertThat(r.labelFee()).isEqualByComparingTo("0.50");
  }

  @Test
  void phíLabelKhôngNhânTheoQuantity() {
    // Khác Swift POD: qty bao nhiêu cũng chỉ 0.50 cho cả package.
    FakeSupplierPrices prices = labelPrices();

    assertThat(labelFeeOfSingleLine(prices, 2)).isEqualByComparingTo("0.50");
    assertThat(labelFeeOfSingleLine(prices, 3)).isEqualByComparingTo("0.50");
    assertThat(labelFeeOfSingleLine(prices, 4)).isEqualByComparingTo("0.50");
  }

  @Test
  void giáLabelChỉThuỞMộtDòngCủaPackage_dòngCònLạiBằng0() {
    Map<String, SupplierCostLineResult> byKey =
        byKey(
            calc.calculate(
                List.of(
                    line("l1", "PK1", "G|SG1", 2, ShippingMethod.STANDARD),
                    line("l2", "PK1", "G|SG1", 1, ShippingMethod.STANDARD)),
                labelPrices(),
                NO_TAX));

    // Tổng package = 0.50 (adding khai 0.00): dòng "first" ăn 0.50, dòng sau 0.00.
    assertThat(byKey.get("l1").labelFee()).isEqualByComparingTo("0.50");
    assertThat(byKey.get("l2").labelFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void mỗiPackageThuLạiGiáLabel_dùCùngShippingGroup() {
    Map<String, SupplierCostLineResult> byKey =
        byKey(
            calc.calculate(
                List.of(
                    line("l1", "PK1", "G|SG1", 1, ShippingMethod.STANDARD),
                    line("l2", "PK2", "G|SG1", 1, ShippingMethod.STANDARD)),
                labelPrices(),
                NO_TAX));

    assertThat(byKey.get("l1").labelFee()).isEqualByComparingTo("0.50");
    assertThat(byKey.get("l2").labelFee()).isEqualByComparingTo("0.50");
  }

  @Test
  void skuThường_khôngThuLabelDùReportBậtCờ() {
    // Trigger là BẢNG GIÁ (variant có khai ORDER_WITH_LABEL), không phải cờ addon của report.
    FakeSupplierPrices prices = new FakeSupplierPrices().zone("US").blank("v1", "5.00");
    SupplierCostLine withLabelFlag =
        lineWithServices("l1", "PK1", 3, new SupplierCostServices(false, true, false));

    SupplierCostLineResult r = calc.calculate(List.of(withLabelFlag), prices, NO_TAX).get(0);

    assertThat(r.labelFee()).isEqualByComparingTo("0.00");
  }

  // ----- Base / priority / proactive -----

  @Test
  void phíInTínhChoMọiMặt_baseKhôngSoTier() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("US")
            .blank("v1", "5.00")
            .print("v1", SupplierFeeTypes.FRONT_PRINT, "1.00")
            .print("v1", SupplierFeeTypes.BACK_PRINT, "1.00");

    SupplierCostLineResult r =
        calc.calculate(
                List.of(lineWithSides("l1", 2, new SupplierCostSides(1, 1, 0))), prices, NO_TAX)
            .get(0);

    // (5.00 + 1.00 + 1.00) × 2 = 14.00
    assertThat(r.printFee()).isEqualByComparingTo("2.00");
    assertThat(r.baseCost()).isEqualByComparingTo("14.00");
  }

  @Test
  void priorityVàoCộtLabel_khôngCộngVàoBase() {
    // Bảng giá thật của Gearment để trống Priority; test khai giá để khoá CỘT chứa khoản này.
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("US")
            .blank("v1", "5.00")
            .addon("v1", SupplierFeeTypes.PRIORITY, "0.50", "0.25");
    SupplierCostLine withPriority =
        lineWithServices("l1", "PK1", 2, new SupplierCostServices(true, false, false));

    SupplierCostLineResult r = calc.calculate(List.of(withPriority), prices, NO_TAX).get(0);

    assertThat(r.baseCost()).isEqualByComparingTo("10.00");
    assertThat(r.priorityFee()).isEqualByComparingTo("0.75");
    assertThat(r.labelFee()).isEqualByComparingTo("0.75");
    assertThat(r.total()).isEqualByComparingTo("10.75");
  }

  @Test
  void proactiveTrackingLuônBằng0_vìBảngGiáGhiChữChứKhôngPhảiGiá() {
    FakeSupplierPrices prices = new FakeSupplierPrices().zone("US").blank("v1", "5.00");
    SupplierCostLine withProactive =
        lineWithServices("l1", "PK1", 4, new SupplierCostServices(false, false, true));

    SupplierCostLineResult r = calc.calculate(List.of(withProactive), prices, NO_TAX).get(0);

    assertThat(r.proactiveFee()).isEqualByComparingTo("0.00");
    assertThat(r.labelFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void khôngTraĐượcGiá_dòngBịĐánhDấuThiếuGiá() {
    FakeSupplierPrices prices = new FakeSupplierPrices().zone("US");

    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "G|SG1", 1, ShippingMethod.STANDARD)), prices, NO_TAX)
            .get(0);

    assertThat(r.priced()).isFalse();
    assertThat(r.missingReason()).isEqualTo("chưa có giá trả sup cho variant");
  }

  // ----- Đợt giá theo payment_date (xưởng này đổi giá nhiều đợt) -----

  @Test
  void mọiKhoảnTiềnĐềuLấyTheoĐỢTHiệuLựcỞPaymentDateCủaĐơn() {
    // 3 đợt như dữ liệu thật của Gearment: 10/7, 15/7, 1/8 — blank VÀ giá ship đều đổi theo đợt.
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("US")
            .from(LocalDateTime.of(2026, 7, 10, 0, 0))
            .blank("v1", "10.00")
            .ship("v1", ShippingMethod.ECONOMY, "US", "5.99", "2.00")
            .from(LocalDateTime.of(2026, 7, 15, 0, 0))
            .blank("v1", "11.00")
            .ship("v1", ShippingMethod.ECONOMY, "US", "6.99", "2.00")
            .from(LocalDateTime.of(2026, 8, 1, 0, 0))
            .blank("v1", "12.00")
            .ship("v1", ShippingMethod.ECONOMY, "US", "7.99", "2.00");

    assertBaseAndShip(prices, LocalDateTime.of(2026, 7, 12, 9, 0), "10.00", "5.99");
    assertBaseAndShip(prices, LocalDateTime.of(2026, 7, 20, 9, 0), "11.00", "6.99");
    assertBaseAndShip(prices, LocalDateTime.of(2026, 8, 5, 9, 0), "12.00", "7.99");
  }

  @Test
  void đơnThanhToánTrướcMọiĐợtGiá_ănĐợtSỚMNhấtChứKhôngMấtGiá() {
    // Đợt 1/7 đã bị thu hồi nên đợt sớm nhất còn active là 10/7; đơn 5/7 phải ăn giá 10/7 chứ
    // không bị đánh dấu thiếu giá.
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .zone("US")
            .from(LocalDateTime.of(2026, 7, 10, 0, 0))
            .blank("v1", "10.00")
            .from(LocalDateTime.of(2026, 8, 1, 0, 0))
            .blank("v1", "12.00");

    SupplierCostLineResult r =
        calc.calculate(List.of(paidAt(LocalDateTime.of(2026, 7, 5, 9, 0))), prices, NO_TAX).get(0);

    assertThat(r.priced()).isTrue();
    assertThat(r.baseCost()).isEqualByComparingTo("10.00");
  }

  private void assertBaseAndShip(
      FakeSupplierPrices prices, LocalDateTime paidAt, String base, String ship) {
    SupplierCostLineResult r = calc.calculate(List.of(paidAt(paidAt)), prices, NO_TAX).get(0);
    assertThat(r.baseCost()).isEqualByComparingTo(base);
    assertThat(r.shippingFee()).isEqualByComparingTo(ship);
  }

  /** Dòng 1 sản phẩm đi Economy, không mặt in, thanh toán vào mốc chỉ định. */
  private static SupplierCostLine paidAt(LocalDateTime paymentDate) {
    return new SupplierCostLine(
        "l1",
        "OD1",
        "PK1",
        "G|SG1",
        "v1",
        "loc-gearment",
        1,
        new SupplierCostSides(0, 0, 0),
        SupplierCostServices.NONE,
        "US",
        null,
        ShippingMethod.ECONOMY,
        new SupplierTaxLineInfo(paymentDate, false, false, false, false, null));
  }

  // ----- Helpers -----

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

  private static SupplierCostLine line(
      String key, String packageId, String shipmentKey, int qty, ShippingMethod method) {
    return new SupplierCostLine(
        key,
        "OD1",
        packageId,
        shipmentKey,
        "v1",
        "loc-gearment",
        qty,
        new SupplierCostSides(0, 0, 0),
        SupplierCostServices.NONE,
        "US",
        null,
        method,
        SupplierTaxLineInfo.none());
  }

  private static SupplierCostLine lineWithSides(String key, int qty, SupplierCostSides sides) {
    return new SupplierCostLine(
        key,
        "OD1",
        "PK1",
        "G|SG1",
        "v1",
        "loc-gearment",
        qty,
        sides,
        SupplierCostServices.NONE,
        "US",
        null,
        ShippingMethod.STANDARD,
        SupplierTaxLineInfo.none());
  }

  private static SupplierCostLine lineWithServices(
      String key, String packageId, int qty, SupplierCostServices services) {
    return new SupplierCostLine(
        key,
        "OD1",
        packageId,
        "G|SG1",
        "v1",
        "loc-gearment",
        qty,
        new SupplierCostSides(0, 0, 0),
        services,
        "US",
        null,
        ShippingMethod.STANDARD,
        SupplierTaxLineInfo.none());
  }

  private static SupplierCostLine lineWithTax(String key, SupplierTaxLineInfo tax) {
    return new SupplierCostLine(
        key,
        "OD1",
        "PK1",
        "G|SG1",
        "v1",
        "loc-gearment",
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
}
