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
 * Snowdon (Beeful UK): base · ship chỉ có giá UK · label ở CỘT LABEL · thuế CHỈ của UK (đơn EU và
 * nước khác = 0).
 */
class SnowdonSupplierCostCalculatorTest {

  private static final SupplierTaxOrderInfo NO_TAX = SupplierTaxOrderInfo.noTax();
  private static final LocalDateTime PAID_AT = LocalDateTime.of(2026, 8, 1, 0, 0);
  private static final BigDecimal UK_RATE = new BigDecimal("0.20");

  private final SnowdonSupplierCostCalculator calc = new SnowdonSupplierCostCalculator();

  /** Dòng của xưởng UK: {@code workshopInUk = true} như context nạp từ cờ locations.uk. */
  private static SupplierCostLine line(
      String key, String packageId, String country, int qty, int front, int back) {
    return new SupplierCostLine(
        key,
        "OD1",
        packageId,
        "G|" + packageId,
        "v1",
        "loc-beeful-uk",
        qty,
        new SupplierCostSides(front, back, 0),
        SupplierCostServices.NONE,
        country,
        null,
        ShippingMethod.STANDARD,
        new SupplierTaxLineInfo(PAID_AT, false, true, false, true, BigDecimal.ZERO));
  }

  private static Map<String, SupplierCostLineResult> byKey(List<SupplierCostLineResult> rows) {
    return rows.stream()
        .collect(Collectors.toMap(SupplierCostLineResult::lineKey, Function.identity()));
  }

  /** Bảng giá: phôi + phí in + CHỈ có giá ship cho UK. */
  private static FakeSupplierPrices ukPrices() {
    return new FakeSupplierPrices()
        .zone("C_GB")
        .blank("v1", "5.00")
        .print("v1", SupplierFeeTypes.FRONT_PRINT, "1.50")
        .ship("v1", ShippingMethod.STANDARD, "C_GB", "4.00", "1.00");
  }

  @Test
  void tagLàSnowdon() {
    assertThat(calc.workshopTag()).isEqualTo("Snowdon");
  }

  @Test
  void baseGồmPhôiVàCácMặtIn_nhânQty() {
    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "PK1", "GB", 2, 1, 1)), ukPrices(), NO_TAX).get(0);

    assertThat(r.printFee()).isEqualByComparingTo("3.00"); // front 1.50 + back fallback 1.50
    assertThat(r.baseCost()).isEqualByComparingTo("16.00"); // (5.00 + 3.00) × 2
  }

  @Test
  void đơnUk_shipLấyGiáUkVàThuMộtLầnMỗiShipment() {
    List<SupplierCostLine> lines =
        List.of(line("l1", "PK1", "GB", 1, 1, 0), line("l2", "PK1", "GB", 1, 1, 0));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, ukPrices(), NO_TAX));

    assertThat(rows.get("l1").shippingFee()).isEqualByComparingTo("4.00");
    assertThat(rows.get("l2").shippingFee()).isEqualByComparingTo("1.00");
  }

  @Test
  void đơnNướcKhác_bảngGiáKhôngKhaiShip_thìShipBằngKhông() {
    // Đơn Đức → zone C_DE, bảng giá chỉ khai C_GB → tra không ra, KHÔNG fallback sang giá UK.
    FakeSupplierPrices prices = ukPrices().zone("C_DE");

    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "PK1", "DE", 1, 1, 0)), prices, NO_TAX).get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
    assertThat(r.baseCost()).isEqualByComparingTo("6.50");
    assertThat(r.total()).isEqualByComparingTo("6.50");
  }

  @Test
  void skuOrderWithLabel_giáLabelỞCộtLabel_khôngVàoBaseHayShip() {
    FakeSupplierPrices prices =
        ukPrices().addon("v1", SupplierFeeTypes.ORDER_WITH_LABEL, "0.60", "0.00");

    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "PK1", "GB", 2, 1, 0)), prices, NO_TAX).get(0);

    assertThat(r.labelFee()).isEqualByComparingTo("0.60"); // 1 lần / package, không × qty
    assertThat(r.baseCost()).isEqualByComparingTo("13.00"); // (5.00 + 1.50) × 2 — không có label
    // Ship theo luật chuẩn: first 4.00 + adding 1.00 × (qty−1); KHÔNG cộng giá label vào đây.
    assertThat(r.shippingFee()).isEqualByComparingTo("5.00");
    assertThat(r.total()).isEqualByComparingTo("18.60");
  }

  @Test
  void giáLabelThuMộtLầnMỗiPackage() {
    FakeSupplierPrices prices =
        ukPrices().addon("v1", SupplierFeeTypes.ORDER_WITH_LABEL, "0.60", "0.00");
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "PK1", "GB", 1, 1, 0),
            line("l2", "PK1", "GB", 1, 1, 0),
            line("l3", "PK2", "GB", 1, 1, 0));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices, NO_TAX));

    assertThat(rows.get("l1").labelFee()).isEqualByComparingTo("0.60");
    assertThat(rows.get("l2").labelFee()).isEqualByComparingTo("0.00");
    assertThat(rows.get("l3").labelFee()).isEqualByComparingTo("0.60");
  }

  @Test
  void đơnUk_thuVatUkTrênBaseCộngShip() {
    SupplierTaxOrderInfo ukOrder = new SupplierTaxOrderInfo(UK_RATE, false, true, false);

    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "PK1", "GB", 1, 1, 0)), ukPrices(), ukOrder).get(0);

    assertThat(r.baseCost()).isEqualByComparingTo("6.50");
    assertThat(r.shippingFee()).isEqualByComparingTo("4.00");
    assertThat(r.taxCost()).isEqualByComparingTo("2.10"); // 20% × 10.50
    assertThat(r.total()).isEqualByComparingTo("12.60");
  }

  @Test
  void đơnEu_khôngThuThuế_dùCôngThứcChuẩnSẽRơiVàoNhánhIoss() {
    // Xưởng ngoài EU + report không có số IOSS → công thức chuẩn sẽ thu VAT; xưởng này thì KHÔNG.
    FakeSupplierPrices prices = ukPrices().zone("C_DE");
    SupplierTaxOrderInfo euOrder =
        new SupplierTaxOrderInfo(new BigDecimal("0.19"), true, false, false);

    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "PK1", "DE", 1, 1, 0)), prices, euOrder).get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("6.50");
  }

  @Test
  void đơnUk_sellerMiễnVat_khôngThuThuế() {
    SupplierTaxOrderInfo exempt = new SupplierTaxOrderInfo(UK_RATE, false, true, true);

    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "PK1", "GB", 1, 1, 0)), ukPrices(), exempt).get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
  }

  @Test
  void đơnUk_xưởngChưaBậtCờUk_thìVatUkBằngKhông() {
    // Từ 10/7/2026 luật UK yêu cầu location được đánh dấu thuộc UK; chưa bật cờ → 0.
    SupplierCostLine notFlagged =
        new SupplierCostLine(
            "l1",
            "OD1",
            "PK1",
            "G|PK1",
            "v1",
            "loc-beeful-uk",
            1,
            new SupplierCostSides(1, 0, 0),
            SupplierCostServices.NONE,
            "GB",
            null,
            ShippingMethod.STANDARD,
            new SupplierTaxLineInfo(PAID_AT, false, false, false, true, BigDecimal.ZERO));
    SupplierTaxOrderInfo ukOrder = new SupplierTaxOrderInfo(UK_RATE, false, true, false);

    assertThat(calc.calculate(List.of(notFlagged), ukPrices(), ukOrder).get(0).taxCost())
        .isEqualByComparingTo("0.00");
  }

  /**
   * Giá vốn KHÔNG bám cờ thuế của report: đơn UK mà report để cột tax bằng 0 thì VẪN thu VAT UK —
   * tiền trả xưởng theo quy tắc, không theo việc report có ghi hay không.
   */
  @Test
  void reportGhiDòngKhôngCóThuế_vẫnThuVatUk() {
    SupplierCostLine noTaxFlag =
        new SupplierCostLine(
            "l1",
            "OD1",
            "PK1",
            "G|PK1",
            "v1",
            "loc-beeful-uk",
            1,
            new SupplierCostSides(1, 0, 0),
            SupplierCostServices.NONE,
            "GB",
            null,
            ShippingMethod.STANDARD,
            new SupplierTaxLineInfo(PAID_AT, false, true, false, false, BigDecimal.ZERO));
    SupplierTaxOrderInfo ukOrder = new SupplierTaxOrderInfo(UK_RATE, false, true, false);

    // base 6.50 + ship 4.00 = 10.50 → 20% = 2.10.
    assertThat(calc.calculate(List.of(noTaxFlag), ukPrices(), ukOrder).get(0).taxCost())
        .isEqualByComparingTo("2.10");
  }

  @Test
  void thiếuGiáPhôi_đánhDấuKhôngTínhĐược() {
    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "PK1", "GB", 1, 1, 0)), new FakeSupplierPrices(), NO_TAX)
            .get(0);

    assertThat(r.priced()).isFalse();
    assertThat(r.missingReason()).contains("giá trả sup");
  }
}
