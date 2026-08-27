package com.leadsgen.accounting.costreport.calc;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.supplier.domain.SupplierFeeTypes;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Breva: phí in khai theo THỨ TỰ mặt ("1st"/"2nd Print Price"), in 2 mặt = blank + 1st + 2nd. Số
 * của test lấy đúng dòng USG5000 trong file "Giá sup - Print Logistic US": blank 2.33 · 1st 2.67 ·
 * 2nd 3.56.
 */
class BrevaSupplierCostCalculatorTest {

  private static final SupplierTaxOrderInfo NO_TAX = SupplierTaxOrderInfo.noTax();

  private final BrevaSupplierCostCalculator calc = new BrevaSupplierCostCalculator();

  /** Bảng giá xưởng: chỉ khai phôi + giá mặt 1/mặt 2 (Sleeve, Neck Label để "Na"). */
  private static FakeSupplierPrices prices() {
    return new FakeSupplierPrices()
        .blank("v1", "2.33")
        .print("v1", SupplierFeeTypes.FIRST_PRINT, "2.67")
        .print("v1", SupplierFeeTypes.SECOND_PRINT, "3.56");
  }

  private static SupplierCostLine line(int qty, int front, int back, int other) {
    return new SupplierCostLine(
        "l1",
        "OD1",
        "PK1",
        "G|SG1",
        "v1",
        "loc-breva",
        qty,
        new SupplierCostSides(front, back, other),
        SupplierCostServices.NONE,
        "US",
        null,
        ShippingMethod.STANDARD,
        SupplierTaxLineInfo.none());
  }

  private SupplierCostLineResult calc(SupplierCostLine line, FakeSupplierPrices prices) {
    return calc.calculate(List.of(line), prices, NO_TAX).get(0);
  }

  @Test
  void tagLàBreva() {
    assertThat(calc.workshopTag()).isEqualTo("Breva");
  }

  @Test
  void inMộtMặt_lấyGiáMặtThứNhất() {
    SupplierCostLineResult r = calc(line(1, 1, 0, 0), prices());

    assertThat(r.printFee()).isEqualByComparingTo("2.67");
    assertThat(r.baseCost()).isEqualByComparingTo("5.00"); // 2.33 + 2.67
  }

  @Test
  void inHaiMặt_cộngCảGiáMặt1VàMặt2_khôngThayThế() {
    SupplierCostLineResult r = calc(line(1, 1, 1, 0), prices());

    assertThat(r.printFee()).isEqualByComparingTo("6.23"); // 2.67 + 3.56
    assertThat(r.baseCost()).isEqualByComparingTo("8.56"); // 2.33 + 6.23
    // Dòng này là đơn US ship STANDARD nên còn ăn phí nhãn 0.30 ở cột label.
    assertThat(r.labelFee()).isEqualByComparingTo("0.30");
    assertThat(r.total()).isEqualByComparingTo("8.86");
  }

  @Test
  void mặtĐầuTiênLuônĂnGiáMặt1_dùReportGhiLàMặtSau() {
    // Chỉ in mặt sau (front=0, back=1): giá theo THỨ TỰ nên vẫn là mặt thứ nhất = 2.67,
    // KHÔNG phải 3.56 như cách map 1st→front / 2nd→back.
    SupplierCostLineResult r = calc(line(1, 0, 1, 0), prices());

    assertThat(r.printFee()).isEqualByComparingTo("2.67");
  }

  @Test
  void phíInNhânTheoQty() {
    SupplierCostLineResult r = calc(line(3, 1, 1, 0), prices());

    assertThat(r.printFee()).isEqualByComparingTo("6.23"); // báo cho 1 sản phẩm
    assertThat(r.baseCost()).isEqualByComparingTo("25.68"); // (2.33 + 6.23) × 3
  }

  @Test
  void khôngInMặtNào_phíInBằngKhông() {
    SupplierCostLineResult r = calc(line(2, 0, 0, 0), prices());

    assertThat(r.printFee()).isEqualByComparingTo("0.00");
    assertThat(r.baseCost()).isEqualByComparingTo("4.66");
  }

  @Test
  void từMặtThứBa_ănGiáSleeve_bảngGiáTrốngThìBằngGiáHaiMặt() {
    // Bảng giá không khai Sleeve → 3 mặt vẫn = 1st + 2nd.
    assertThat(calc(line(1, 1, 1, 1), prices()).printFee()).isEqualByComparingTo("6.23");
    // Khai Sleeve 1.00 → mặt thứ 3 ăn thêm 1.00.
    FakeSupplierPrices withSleeve = prices().print("v1", SupplierFeeTypes.SLEEVE_PRINT, "1.00");
    assertThat(calc(line(1, 1, 1, 1), withSleeve).printFee()).isEqualByComparingTo("7.23");
    assertThat(calc(line(1, 1, 1, 2), withSleeve).printFee()).isEqualByComparingTo("8.23");
  }

  @Test
  void khôngCóGiáShipNàoTrongBảngGiá_shipLuônBằngKhông() {
    // Kể cả zone WW: bảng giá xưởng không khai cột ship nào.
    FakeSupplierPrices ww = new FakeSupplierPrices().zone("WW").blank("v1", "2.33");
    SupplierCostLineResult r =
        calc.calculate(
                List.of(usLine("l1", "PK1", 1, ShippingMethod.STANDARD, "Germany")), ww, NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
    assertThat(r.labelFee()).isEqualByComparingTo("0.00"); // ngoài US → không thu phí nhãn
  }

  /** Dòng US theo method chỉ định, không dịch vụ report. */
  private static SupplierCostLine usLine(
      String key, String packageId, int qty, ShippingMethod method, String country) {
    return new SupplierCostLine(
        key,
        "OD1",
        packageId,
        "G|" + packageId,
        "v1",
        "loc-breva",
        qty,
        new SupplierCostSides(1, 0, 0),
        SupplierCostServices.NONE,
        country,
        null,
        method,
        SupplierTaxLineInfo.none());
  }

  @Test
  void shipVàoUsBằngEconomyStandardExpress_thu0Chấm3VàoLabel() {
    for (ShippingMethod method :
        List.of(ShippingMethod.ECONOMY, ShippingMethod.STANDARD, ShippingMethod.EXPRESS)) {
      SupplierCostLineResult r =
          calc.calculate(List.of(usLine("l1", "PK1", 1, method, "US")), prices(), NO_TAX).get(0);
      assertThat(r.labelFee()).as("%s", method).isEqualByComparingTo("0.30");
      assertThat(r.shippingFee()).as("%s", method).isEqualByComparingTo("0.00");
      assertThat(r.total()).as("%s", method).isEqualByComparingTo("5.30"); // 2.33 + 2.67 + 0.30
    }
  }

  @Test
  void priorityExpressVàoUs_khôngThuPhíNhãn() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(usLine("l1", "PK1", 1, ShippingMethod.PRIORITY_EXPRESS, "US")),
                prices(),
                NO_TAX)
            .get(0);

    assertThat(r.labelFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void phíNhãn0Chấm3ThuMộtLầnMỗiPackage() {
    List<SupplierCostLine> lines =
        List.of(
            usLine("l1", "PK1", 1, ShippingMethod.STANDARD, "US"),
            usLine("l2", "PK1", 1, ShippingMethod.STANDARD, "US"),
            usLine("l3", "PK2", 1, ShippingMethod.STANDARD, "US"));

    List<SupplierCostLineResult> rows = calc.calculate(lines, prices(), NO_TAX);

    assertThat(rows.get(0).labelFee()).isEqualByComparingTo("0.30");
    assertThat(rows.get(1).labelFee()).isEqualByComparingTo("0.00");
    assertThat(rows.get(2).labelFee()).isEqualByComparingTo("0.30");
  }

  @Test
  void skuOrderWithLabel_chỉThuGiáBảngGiá_khôngCộngThêmPhíNhãn() {
    // Bảng giá khai Label 0.30 / 0.00 cho SKU order-with-label → package đó KHÔNG ăn thêm 0.30.
    FakeSupplierPrices prices =
        prices().addon("v1", SupplierFeeTypes.ORDER_WITH_LABEL, "0.30", "0.00");

    SupplierCostLineResult r =
        calc.calculate(
                List.of(usLine("l1", "PK1", 3, ShippingMethod.STANDARD, "US")), prices, NO_TAX)
            .get(0);

    assertThat(r.labelFee()).isEqualByComparingTo("0.30"); // 1 lần / package, không × qty
  }

  @Test
  void khôngThuThuế_kểCảĐơnEuVàThuếNhậpKhẩuĐãGắnSẵn() {
    FakeSupplierPrices prices = prices().zone("WW");
    SupplierCostLine deLine =
        new SupplierCostLine(
            "l1",
            "OD1",
            "PK1",
            "G|SG1",
            "v1",
            "loc-breva",
            1,
            new SupplierCostSides(1, 0, 0),
            SupplierCostServices.NONE,
            "Germany",
            null,
            ShippingMethod.STANDARD,
            new SupplierTaxLineInfo(
                java.time.LocalDateTime.of(2026, 8, 1, 0, 0),
                false,
                false,
                false,
                true,
                new java.math.BigDecimal("3.50")));
    SupplierTaxOrderInfo euOrder =
        new SupplierTaxOrderInfo(new java.math.BigDecimal("0.19"), true, false, false);

    SupplierCostLineResult r = calc.calculate(List.of(deLine), prices, euOrder).get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("5.00"); // 2.33 + 2.67
  }
}
