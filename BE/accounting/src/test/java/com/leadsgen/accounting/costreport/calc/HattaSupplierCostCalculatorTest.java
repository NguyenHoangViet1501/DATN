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
 * Textildruck (tag Hatta, xưởng Đức): base ra base, SHIP theo CÂN cả kiện <b>+ phụ phí 0.66 /
 * kiện</b>, KHÔNG label, KHÔNG thuế, và chỉ method {@code STANDARD} mới có giá.
 *
 * <p>Số theo bảng thật: {@code BE} 7.43 (≤100g) · 9.35 (≤900g) · 18.90 (≤25.000g); {@code DE} tách
 * nhóm — {@code MUG} 5.63 và {@code OTHER_PRODUCTS} 4.45.
 */
class HattaSupplierCostCalculatorTest {

  private static final SupplierTaxOrderInfo NO_TAX = SupplierTaxOrderInfo.noTax();
  private static final LocalDateTime PAID_AT = LocalDateTime.of(2026, 8, 1, 0, 0);
  private static final String TEE = "Unisex T-Shirt | Gildan 5000 (EU)";
  private static final String MUG = "Ceramic Mug 11oz";
  private static final String JAR = "Mason Jar 14oz (EU)";

  private final HattaSupplierCostCalculator calc = new HattaSupplierCostCalculator();

  private static SupplierCostLine line(
      String key,
      String shipmentKey,
      int qty,
      String country,
      String productName,
      ShippingMethod method) {
    return new SupplierCostLine(
        key,
        "OD1",
        "PK1",
        shipmentKey,
        "v1",
        "loc-textildruck",
        qty,
        new SupplierCostSides(1, 0, 0),
        SupplierCostServices.NONE,
        country,
        null,
        method,
        new SupplierTaxLineInfo(PAID_AT, true, false, false, true, BigDecimal.ZERO),
        "EUG5000",
        productName);
  }

  private static Map<String, SupplierCostLineResult> byKey(List<SupplierCostLineResult> rows) {
    return rows.stream()
        .collect(Collectors.toMap(SupplierCostLineResult::lineKey, Function.identity()));
  }

  /** Bảng giá thật rút gọn: blank + cân 90g + bậc ship của Bỉ (ALL) và Đức (MUG/OTHER). */
  private static FakeSupplierPrices prices() {
    return new FakeSupplierPrices()
        .blank("v1", "6.02")
        .weight("v1", "90")
        .shipWeight("Hatta", "Belgium", "ALL", 100, "7.43")
        .shipWeight("Hatta", "Belgium", "ALL", 900, "9.35")
        .shipWeight("Hatta", "Belgium", "ALL", 25000, "18.90")
        .shipWeight("Hatta", "Germany", "MUG", 1000, "5.63")
        .shipWeight("Hatta", "Germany", "OTHER_PRODUCTS", 1000, "4.45");
  }

  @Test
  void tagLàHatta() {
    assertThat(calc.workshopTag()).isEqualTo("Hatta");
  }

  /** Ship = giá bậc cân + 0.66; label và thuế luôn 0. */
  @Test
  void shipBằngGiáBậcCânCộngPhụPhí() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "G|SG1", 1, "Belgium", TEE, ShippingMethod.STANDARD)),
                prices(),
                NO_TAX)
            .get(0);

    assertThat(r.baseCost()).isEqualByComparingTo("6.02");
    assertThat(r.shippingFee()).isEqualByComparingTo("8.09"); // 90g → bậc 100 = 7.43 + 0.66
    assertThat(r.labelFee()).isEqualByComparingTo("0.00");
    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("14.11");
  }

  /** Cân cả KIỆN quyết định bậc, và phụ phí cũng chỉ thu MỘT lần / kiện. */
  @Test
  void cânTínhCảKiện_thuMộtLầnMỗiShipment() {
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "G|SG1", 3, "Belgium", TEE, ShippingMethod.STANDARD),
            line("l2", "G|SG1", 2, "Belgium", TEE, ShippingMethod.STANDARD));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices(), NO_TAX));

    // 5 × 90 = 450g → bậc 900 = 9.35, cộng 0.66 một lần = 10.01.
    assertThat(rows.get("l1").shippingFee()).isEqualByComparingTo("10.01");
    assertThat(rows.get("l2").shippingFee()).isEqualByComparingTo("0.00");
  }

  /** Nặng hơn bậc cuối (25.000g) thì kẹp giá bậc cuối rồi mới cộng phụ phí. */
  @Test
  void vượtBậcCuối_lấyGiáBậcCuốiCộngPhụPhí() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "G|SG1", 300, "Belgium", TEE, ShippingMethod.STANDARD)),
                prices(),
                NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("19.56"); // 27kg → 18.90 + 0.66
  }

  @Test
  void đứcKiệnToànMug_ănGiáNhómMug() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "G|SG1", 1, "Germany", MUG, ShippingMethod.STANDARD)),
                prices(),
                NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("6.29"); // 5.63 + 0.66
  }

  @Test
  void đứcHàngKhác_ănGiáNhómOtherProducts() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "G|SG1", 1, "Germany", TEE, ShippingMethod.STANDARD)),
                prices(),
                NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("5.11"); // 4.45 + 0.66
  }

  /** Tên KHÔNG có chữ "mug" (Mason Jar) → tính là hàng khác. */
  @Test
  void tênKhôngCóChữMug_tínhLàHàngKhác() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "G|SG1", 1, "Germany", JAR, ShippingMethod.STANDARD)),
                prices(),
                NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("5.11");
  }

  /** Nhận mug KHÔNG phân biệt hoa/thường. */
  @Test
  void tênMugViếtHoaThường_vẫnNhậnRa() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(
                    line(
                        "l1",
                        "G|SG1",
                        1,
                        "Germany",
                        "GLITTER MUG 11OZ (EU)",
                        ShippingMethod.STANDARD)),
                prices(),
                NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("6.29");
  }

  /** Kiện TRỘN mug với hàng khác → tính theo nhóm hàng khác. */
  @Test
  void kiệnTrộnMugVàHàngKhác_tínhTheoNhómHàngKhác() {
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "G|SG1", 1, "Germany", MUG, ShippingMethod.STANDARD),
            line("l2", "G|SG1", 1, "Germany", TEE, ShippingMethod.STANDARD));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices(), NO_TAX));

    assertThat(rows.get("l1").shippingFee()).isEqualByComparingTo("5.11");
    assertThat(rows.get("l2").shippingFee()).isEqualByComparingTo("0.00");
  }

  /** Nước không tách nhóm: mug cũng ăn giá ALL. */
  @Test
  void nướcKhôngTáchNhóm_mugCũngĂnGiáAll() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "G|SG1", 1, "Belgium", MUG, ShippingMethod.STANDARD)),
                prices(),
                NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("8.09");
  }

  @Test
  void methodKhácStandard_shipBằngKhông() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "G|SG1", 1, "Belgium", TEE, ShippingMethod.EXPRESS)),
                prices(),
                NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
    assertThat(r.priced()).isTrue();
  }

  /** Nước chưa có trong bảng bậc → ship 0 và VẪN tính được giá (khác Rocky). */
  @Test
  void nướcChưaCóBảngBậc_shipBằngKhôngChứKhôngThiếuGiá() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "G|SG1", 1, "Norway", TEE, ShippingMethod.STANDARD)),
                prices(),
                NO_TAX)
            .get(0);

    assertThat(r.priced()).isTrue();
    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void khôngThuThuế_kểCảĐơnEu() {
    SupplierTaxOrderInfo euOrder =
        new SupplierTaxOrderInfo(new BigDecimal("0.19"), true, false, false, "DE");

    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "G|SG1", 1, "Germany", TEE, ShippingMethod.STANDARD)),
                prices(),
                euOrder)
            .get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
  }

  @Test
  void labelLuônKhôngThu_dùBảngGiáCóKhai() {
    FakeSupplierPrices withLabel =
        prices().addon("v1", SupplierFeeTypes.ORDER_WITH_LABEL, "0.50", "0.00");
    SupplierCostLine withService =
        new SupplierCostLine(
            "l1",
            "OD1",
            "PK1",
            "G|SG1",
            "v1",
            "loc-textildruck",
            1,
            new SupplierCostSides(1, 0, 0),
            new SupplierCostServices(false, true, false),
            "Belgium",
            null,
            ShippingMethod.STANDARD,
            new SupplierTaxLineInfo(PAID_AT, true, false, false, true, BigDecimal.ZERO),
            "EUG5000",
            TEE);

    SupplierCostLineResult r = calc.calculate(List.of(withService), withLabel, NO_TAX).get(0);

    assertThat(r.labelFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void thiếuGiáPhôi_đánhDấuKhôngTínhĐược() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "G|SG1", 1, "Belgium", TEE, ShippingMethod.STANDARD)),
                new FakeSupplierPrices(),
                NO_TAX)
            .get(0);

    assertThat(r.priced()).isFalse();
    assertThat(r.missingReason()).contains("giá trả sup");
  }
}
