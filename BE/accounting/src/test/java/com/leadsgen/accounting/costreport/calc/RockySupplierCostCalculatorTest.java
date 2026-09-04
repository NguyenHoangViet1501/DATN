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
 * Rocky: base/label theo công thức chuẩn, SHIP tính THEO CÂN của cả kiện (không dùng giá ship theo
 * zone trong bảng giá nữa), CHƯA tính thuế. Tag {@code Rocky} và {@code Rocky UK} dùng chung một
 * luật và dùng chung MỘT bảng giá ship (bảng của {@code Rocky}).
 *
 * <p>Số theo bảng thật: {@code PL} 4.38 (≤249g) · 4.53 (≤499g); {@code GB} tách 2 nhóm — {@code
 * POSTER} 6.50 và {@code OTHER_PRODUCTS} 5.27 ở bậc 249, cả hai chỉ khai tới 4999g.
 */
class RockySupplierCostCalculatorTest {

  private static final SupplierTaxOrderInfo NO_TAX = SupplierTaxOrderInfo.noTax();
  private static final LocalDateTime PAID_AT = LocalDateTime.of(2026, 8, 1, 0, 0);
  private static final String SHIRT = "EUBC3001";
  private static final String POSTER = "EUPOSTER_L";

  private final RockySupplierCostCalculator calc = new RockySupplierCostCalculator();

  private static SupplierCostLine line(
      String key, String shipmentKey, int qty, String country, String shortcode) {
    return line(key, shipmentKey, qty, country, shortcode, SupplierCostServices.NONE, "0");
  }

  private static SupplierCostLine line(
      String key,
      String shipmentKey,
      int qty,
      String country,
      String shortcode,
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
        new SupplierTaxLineInfo(PAID_AT, false, true, false, true, new BigDecimal(importSurcharge)),
        shortcode);
  }

  private static Map<String, SupplierCostLineResult> byKey(List<SupplierCostLineResult> rows) {
    return rows.stream()
        .collect(Collectors.toMap(SupplierCostLineResult::lineKey, Function.identity()));
  }

  /**
   * Bảng giá thật rút gọn: blank + cân sản phẩm + bậc ship của Ba Lan và Anh.
   *
   * <p>Khoá nước ở fake là TÊN NƯỚC (đúng thứ calculator truyền xuống); việc đổi tên → ISO2 là việc
   * của tầng dữ liệu thật ({@code SupplierCostPriceLookup}), không phải của công thức.
   */
  private static FakeSupplierPrices prices() {
    return new FakeSupplierPrices()
        .blank("v1", "3.54")
        .weight("v1", "170")
        .shipWeight("Rocky", "Poland", "ALL", 249, "4.38")
        .shipWeight("Rocky", "Poland", "ALL", 499, "4.53")
        .shipWeight("Rocky", "Poland", "ALL", 749, "4.90")
        .shipWeight("Rocky", "United Kingdom", "POSTER", 249, "6.50")
        .shipWeight("Rocky", "United Kingdom", "POSTER", 4999, "19.51")
        .shipWeight("Rocky", "United Kingdom", "OTHER_PRODUCTS", 249, "5.27")
        .shipWeight("Rocky", "United Kingdom", "OTHER_PRODUCTS", 4999, "19.51");
  }

  @Test
  void haiTagCùngMộtLuật() {
    assertThat(calc.workshopTag()).isEqualTo("Rocky");
    assertThat(new RockyUkSupplierCostCalculator().workshopTag()).isEqualTo("Rocky UK");
    // Cùng xưởng → cùng công thức, không được lệch nhau.
    assertThat(new RockyUkSupplierCostCalculator()).isInstanceOf(RockySupplierCostCalculator.class);
  }

  /** Rocky UK đọc bảng ship của Rocky: khai một bộ là cả hai tag ăn được. */
  @Test
  void rockyUkDùngChungBảngShipCủaRocky() {
    SupplierCostLineResult r =
        new RockyUkSupplierCostCalculator()
            .calculate(List.of(line("l1", "G|SG1", 1, "Poland", SHIRT)), prices(), NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("4.38");
  }

  @Test
  void baseGồmPhôiVàMọiMặtIn_nhânQty() {
    // Phôi 3.54 + front 1.00 + back 1.00 = 5.54 → ×2 = 11.08.
    FakeSupplierPrices prices = prices().print("v1", SupplierFeeTypes.FRONT_PRINT, "1.00");

    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "G|SG1", 2, "Poland", SHIRT)), prices, NO_TAX).get(0);

    assertThat(r.printFee()).isEqualByComparingTo("2.00");
    assertThat(r.baseCost()).isEqualByComparingTo("11.08");
    // 170g × 2 = 340g → bậc 499.
    assertThat(r.shippingFee()).isEqualByComparingTo("4.53");
  }

  /** Cân ≤ trần bậc nào thì ăn giá bậc đó: 170g → 249; 340g → 499; 510g → 749. */
  @Test
  void chọnBậcNhỏNhấtCònChứaĐượcCân() {
    assertThat(shipOf(1)).isEqualByComparingTo("4.38");
    assertThat(shipOf(2)).isEqualByComparingTo("4.53");
    assertThat(shipOf(3)).isEqualByComparingTo("4.90");
  }

  private BigDecimal shipOf(int qty) {
    return calc.calculate(List.of(line("l1", "G|SG1", qty, "Poland", SHIRT)), prices(), NO_TAX)
        .get(0)
        .shippingFee();
  }

  /** Cân cả KIỆN quyết định bậc: 2 dòng 170g cùng shipment = 340g → bậc 499, thu MỘT lần. */
  @Test
  void cânTínhCảKiện_thuMộtLầnMỗiShipment() {
    List<SupplierCostLine> lines =
        List.of(line("l1", "G|SG1", 1, "Poland", SHIRT), line("l2", "G|SG1", 1, "Poland", SHIRT));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices(), NO_TAX));

    assertThat(rows.get("l1").shippingFee()).isEqualByComparingTo("4.53");
    assertThat(rows.get("l2").shippingFee()).isEqualByComparingTo("0.00");
  }

  /** Hai shipment khác nhau thì mỗi kiện cân riêng, thu riêng. */
  @Test
  void haiShipment_mỗiKiệnMộtBậcRiêng() {
    List<SupplierCostLine> lines =
        List.of(line("l1", "G|SG1", 1, "Poland", SHIRT), line("l2", "G|SG2", 3, "Poland", SHIRT));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices(), NO_TAX));

    assertThat(rows.get("l1").shippingFee()).isEqualByComparingTo("4.38"); // 170g
    assertThat(rows.get("l2").shippingFee()).isEqualByComparingTo("4.90"); // 510g
  }

  /** Nặng hơn bậc cuối thì KẸP ở bậc cuối (GB chỉ khai tới 4999g) — khác Xufa (báo thiếu giá). */
  @Test
  void vượtBậcCuối_lấyGiáBậcCuối() {
    FakeSupplierPrices heavy = prices().weight("v1", "1000");

    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "G|SG1", 50, "United Kingdom", SHIRT)), heavy, NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("19.51"); // 50kg vẫn tính bậc 4999
  }

  @Test
  void nướcTáchNhómPoster_kiệnToànPosterĂnGiáPoster() {
    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "G|SG1", 1, "United Kingdom", POSTER)), prices(), NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("6.50");
  }

  @Test
  void nướcTáchNhómPoster_hàngKhácĂnGiáOtherProducts() {
    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "G|SG1", 1, "United Kingdom", SHIRT)), prices(), NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("5.27");
  }

  /** Kiện TRỘN poster với hàng khác → tính theo nhóm hàng khác (nhóm bao trùm). */
  @Test
  void kiệnTrộnPosterVàHàngKhác_tínhTheoNhómHàngKhác() {
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "G|SG1", 1, "United Kingdom", POSTER),
            line("l2", "G|SG1", 1, "United Kingdom", SHIRT));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices(), NO_TAX));

    // 340g → GB chỉ khai bậc 249 và 4999 trong test → ceiling ra 4999.
    assertThat(rows.get("l1").shippingFee()).isEqualByComparingTo("19.51");
    assertThat(rows.get("l2").shippingFee()).isEqualByComparingTo("0.00");
  }

  /** Nước không tách nhóm: dù là poster hay áo cũng ăn nhóm ALL. */
  @Test
  void nướcKhôngTáchNhóm_posterCũngĂnGiáAll() {
    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "G|SG1", 1, "Poland", POSTER)), prices(), NO_TAX).get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("4.38");
  }

  /** Nước chưa có trong bảng bậc cân → ĐÁNH DẤU THIẾU GIÁ, không để ship 0 âm thầm. */
  @Test
  void nướcChưaCóBảngBậc_đánhDấuThiếuGiá() {
    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "G|SG1", 1, "Norway", SHIRT)), prices(), NO_TAX).get(0);

    assertThat(r.priced()).isFalse();
    assertThat(r.missingReason()).contains("ship theo cân");
  }

  /** Xưởng chưa khai Weight (gram) của sản phẩm → không đoán cân, đánh dấu thiếu giá. */
  @Test
  void thiếuCânSảnPhẩm_đánhDấuThiếuGiá() {
    FakeSupplierPrices noWeight =
        new FakeSupplierPrices()
            .blank("v1", "3.54")
            .shipWeight("Rocky", "Poland", "ALL", 249, "4.38");

    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "G|SG1", 1, "Poland", SHIRT)), noWeight, NO_TAX).get(0);

    assertThat(r.priced()).isFalse();
    assertThat(r.missingReason()).contains("Weight");
  }

  @Test
  void labelThuTheoShipmentKhiReportBậtDịchVụ() {
    FakeSupplierPrices prices =
        prices().addon("v1", SupplierFeeTypes.ORDER_WITH_LABEL, "0.50", "0.25");
    SupplierCostLine withLabel =
        line("l1", "G|SG1", 2, "Poland", SHIRT, new SupplierCostServices(false, true, false), "0");

    SupplierCostLineResult r = calc.calculate(List.of(withLabel), prices, NO_TAX).get(0);

    assertThat(r.labelFee()).isEqualByComparingTo("0.75"); // 0.50 + 0.25×(2−1)
  }

  /**
   * Thuế CHỈ thu ở Ba Lan: số theo invoice thật của xưởng — {@code (base 4.72 + ship 4.38) × 23% =
   * 2.09}.
   */
  @Test
  void đơnBaLan_thuVat23PhầnTrăm() {
    FakeSupplierPrices prices =
        new FakeSupplierPrices()
            .blank("v1", "4.72")
            .weight("v1", "170")
            .shipWeight("Rocky", "Poland", "ALL", 249, "4.38");
    SupplierCostLine plLine =
        line("l1", "G|SG1", 1, "Poland", "EUG18600", SupplierCostServices.NONE, "0");
    SupplierTaxOrderInfo plOrder =
        new SupplierTaxOrderInfo(new BigDecimal("0.23"), true, false, false, "PL");

    SupplierCostLineResult r = calc.calculate(List.of(plLine), prices, plOrder).get(0);

    assertThat(r.baseCost()).isEqualByComparingTo("4.72");
    assertThat(r.shippingFee()).isEqualByComparingTo("4.38");
    assertThat(r.taxCost()).isEqualByComparingTo("2.09");
    assertThat(r.total()).isEqualByComparingTo("11.19");
  }

  /** Nước EU khác Ba Lan: KHÔNG thu thuế dù xưởng ở EU và đơn có thuế suất. */
  @Test
  void đơnEuKhácBaLan_khôngThuThuế() {
    FakeSupplierPrices prices = prices().shipWeight("Rocky", "Germany", "ALL", 249, "5.13");
    SupplierCostLine deLine =
        line("l1", "G|SG1", 1, "Germany", SHIRT, SupplierCostServices.NONE, "0");
    SupplierTaxOrderInfo deOrder =
        new SupplierTaxOrderInfo(new BigDecimal("0.19"), true, false, false, "DE");

    SupplierCostLineResult r = calc.calculate(List.of(deLine), prices, deOrder).get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("8.67"); // 3.54 + 5.13
  }

  /** Đơn UK cũng không thu thuế (xưởng chỉ thu ở Ba Lan). */
  @Test
  void đơnUk_khôngThuThuế() {
    SupplierTaxOrderInfo ukOrder =
        new SupplierTaxOrderInfo(new BigDecimal("0.20"), false, true, false, "GB");

    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "G|SG1", 1, "United Kingdom", SHIRT)), prices(), ukOrder)
            .get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
  }

  @Test
  void thuếNhậpKhẩuGắnSẵn_khôngThuỞNướcNgoàiBaLan() {
    // Đơn Đức có gắn 3.50 thuế nhập khẩu → vẫn ra tax 0 vì xưởng chỉ thu thuế ở Ba Lan.
    FakeSupplierPrices prices = prices().shipWeight("Rocky", "Germany", "ALL", 249, "5.13");
    SupplierCostLine deLine =
        line("l1", "G|SG1", 1, "Germany", SHIRT, SupplierCostServices.NONE, "3.50");
    SupplierTaxOrderInfo euOrder =
        new SupplierTaxOrderInfo(new BigDecimal("0.19"), true, false, false);

    SupplierCostLineResult r = calc.calculate(List.of(deLine), prices, euOrder).get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("8.67"); // 3.54 + 5.13
  }

  @Test
  void thiếuGiáPhôi_đánhDấuKhôngTínhĐược() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "G|SG1", 1, "Poland", SHIRT)), new FakeSupplierPrices(), NO_TAX)
            .get(0);

    assertThat(r.priced()).isFalse();
    assertThat(r.missingReason()).contains("giá trả sup");
  }
}
