package com.leadsgen.accounting.costreport.calc;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * Xufa (khoá tra = TÊN location, tag là China): base + ship theo bảng giá, KHÔNG thuế; riêng 4
 * shortcode phụ kiện đi EXPRESS vào US/WW thì ship tính THEO CÂN cả kiện.
 *
 * <p>Số theo bảng giá thật: phụ kiện blank 4.70 + {@code Weight (gram) = 120}, giày blank 29–34 và
 * KHÔNG khai cân; ship {@code STANDARD} 2 (US) / 0–5 (WW), {@code EXPRESS} 8 (US) / 6 (WW) — 4
 * shortcode phụ kiện KHÔNG có giá EXPRESS trong bảng giá.
 */
class XufaSupplierCostCalculatorTest {

  private static final SupplierTaxOrderInfo NO_TAX = SupplierTaxOrderInfo.noTax();
  private static final LocalDateTime PAID_AT = LocalDateTime.of(2026, 8, 1, 0, 0);

  private final XufaSupplierCostCalculator calc = new XufaSupplierCostCalculator();

  /**
   * @param variantId {@code acc} = phụ kiện ACC (có cân 120g), {@code shoe} = giày (không cân)
   */
  private static SupplierCostLine line(
      String key,
      String shipmentKey,
      String variantId,
      String shortcode,
      int qty,
      ShippingMethod method) {
    return new SupplierCostLine(
        key,
        "OD1",
        "PK1",
        shipmentKey,
        variantId,
        "loc-xufa",
        qty,
        new SupplierCostSides(1, 0, 0),
        SupplierCostServices.NONE,
        "United States",
        null,
        method,
        new SupplierTaxLineInfo(PAID_AT, false, false, false, true, BigDecimal.ZERO),
        shortcode);
  }

  private static Map<String, SupplierCostLineResult> byKey(List<SupplierCostLineResult> rows) {
    return rows.stream()
        .collect(Collectors.toMap(SupplierCostLineResult::lineKey, Function.identity()));
  }

  /** Bảng giá thật: phụ kiện có cân + KHÔNG có giá express; giày có express nhưng không có cân. */
  private static FakeSupplierPrices prices() {
    return new FakeSupplierPrices()
        .zone("US")
        .blank("acc", "4.70")
        .weight("acc", "120")
        .ship("acc", ShippingMethod.STANDARD, "US", "5.00", "5.00")
        .blank("shoe", "30.00")
        .ship("shoe", ShippingMethod.STANDARD, "US", "2.00", "2.00")
        .ship("shoe", ShippingMethod.EXPRESS, "US", "8.00", "8.00");
  }

  @Test
  void khoáTraLàTênLocationChứKhôngPhảiTagChina() {
    assertThat(calc.workshopTag()).isEqualTo("Xufa");
  }

  // ----- Ship thường theo bảng giá -----

  @Test
  void shipStandard_lấyGiáBảngGiá_khôngDùngBảngCân() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "G1", "acc", "ACC", 3, ShippingMethod.STANDARD)),
                prices(),
                NO_TAX)
            .get(0);

    assertThat(r.baseCost()).isEqualByComparingTo("14.10"); // 4.70 × 3
    // Xưởng khai first = adding = 5.00 → thu theo item: 5.00 + 5.00 × 2.
    assertThat(r.shippingFee()).isEqualByComparingTo("15.00");
    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("29.10");
  }

  @Test
  void shortcodeNgoàiDanhSách_điExpressVẫnLấyGiáBảngGiá() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "G1", "shoe", "FWHCWL", 2, ShippingMethod.EXPRESS)),
                prices(),
                NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("16.00"); // 8.00 + 8.00
    assertThat(r.baseCost()).isEqualByComparingTo("60.00");
  }

  // ----- Ship theo cân (4 shortcode × EXPRESS × US/WW) -----

  @Test
  void bậcCân_dướiNửaKg_thì18Đô() {
    // 120g × 4 = 480g ≤ 500g.
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "G1", "acc", "ACC", 4, ShippingMethod.EXPRESS)),
                prices(),
                NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("18.00");
    assertThat(r.baseCost()).isEqualByComparingTo("18.80"); // 4.70 × 4
    assertThat(r.total()).isEqualByComparingTo("36.80");
  }

  @Test
  void bậcCân_đúngMốcThìVẫnThuộcBậcĐó() {
    // 120g × 5 = 600g → bậc 1kg = 24$; 120g × 9 = 1080g → bậc 1.5kg = 30$.
    Map<String, SupplierCostLineResult> rows =
        byKey(
            calc.calculate(
                List.of(line("l1", "G1", "acc", "ACC", 5, ShippingMethod.EXPRESS)),
                prices(),
                NO_TAX));
    assertThat(rows.get("l1").shippingFee()).isEqualByComparingTo("24.00");

    SupplierCostLineResult nine =
        calc.calculate(
                List.of(line("l1", "G1", "acc", "ACC", 9, ShippingMethod.EXPRESS)),
                prices(),
                NO_TAX)
            .get(0);
    assertThat(nine.shippingFee()).isEqualByComparingTo("30.00");
  }

  @Test
  void bậcCân_sátMốc2kg_thì36Đô() {
    // 120g × 16 = 1920g ≤ 2000g.
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "G1", "acc", "ACC", 16, ShippingMethod.EXPRESS)),
                prices(),
                NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("36.00");
  }

  /** Cân của CẢ KIỆN: nhiều dòng cùng shipment cộng cân lại, và chỉ thu MỘT lần. */
  @Test
  void nhiềuDòngCùngShipment_cộngCânVàThuMộtLần() {
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "G1", "acc", "ACC", 3, ShippingMethod.EXPRESS),
            line("l2", "G1", "acc", "ASC", 3, ShippingMethod.EXPRESS));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices(), NO_TAX));

    // 120 × 6 = 720g → bậc 1kg = 24$, thu 1 lần ở dòng đại diện.
    assertThat(rows.get("l1").shippingFee()).isEqualByComparingTo("24.00");
    assertThat(rows.get("l2").shippingFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void haiShipmentKhácNhau_mỗiKiệnMộtBậcRiêng() {
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "G1", "acc", "ACC", 4, ShippingMethod.EXPRESS),
            line("l2", "G2", "acc", "ACC", 5, ShippingMethod.EXPRESS));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices(), NO_TAX));

    assertThat(rows.get("l1").shippingFee()).isEqualByComparingTo("18.00"); // 480g
    assertThat(rows.get("l2").shippingFee()).isEqualByComparingTo("24.00"); // 600g
  }

  @Test
  void shipWw_cũngÁpBảngCân() {
    FakeSupplierPrices ww = prices().zone("WW");

    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "G1", "acc", "ACC", 4, ShippingMethod.EXPRESS)), ww, NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("18.00");
  }

  @Test
  void zoneNhómNướcKhácUsWw_khôngÁpBảngCân_vềGiáBảngGiá() {
    // Zone nhóm country (vd C_JP) không thuộc luật cân; bảng giá lại không khai EXPRESS cho phụ
    // kiện → ship 0. Không tự ý áp bảng cân cho vùng nghiệp vụ chưa chốt.
    FakeSupplierPrices group = prices().zone("C_JP");

    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "G1", "acc", "ACC", 4, ShippingMethod.EXPRESS)), group, NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
    assertThat(r.priced()).isTrue();
  }

  // ----- Bang xa: zone do xưởng KHÁC cùng tag khai -----

  /**
   * Tag {@code China} gom 5 xưởng; Champy khai {@code US_STATE} (AK/HI/PR/GU) nên Xufa cũng "thấy"
   * zone đó dù bảng giá của mình chỉ có US và WW. Không fallback thì đơn Hawaii ra ship 0.
   */
  @Test
  void đơnBangXa_dùngGiáUsĐấtLiềnVìXưởngKhôngKhaiGiáBangXa() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "G1", "shoe", "FWHCWL", 2, ShippingMethod.STANDARD)),
                statePrices(),
                NO_TAX)
            .get(0);

    // Giá US của giày: 2.00 / 2.00 → 2 item = 4.00 (thay vì 0).
    assertThat(r.shippingFee()).isEqualByComparingTo("4.00");
  }

  @Test
  void đơnBangXa_xưởngCÓKhaiGiáBangXaThìDùngGiáĐó() {
    FakeSupplierPrices withStatePrice =
        new FakeSupplierPrices()
            .zone("US_STATE")
            .blank("shoe", "30.00")
            .ship("shoe", ShippingMethod.STANDARD, "US", "2.00", "2.00")
            .ship("shoe", ShippingMethod.STANDARD, "US_STATE", "9.00", "9.00");

    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "G1", "shoe", "FWHCWL", 1, ShippingMethod.STANDARD)),
                withStatePrice,
                NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("9.00");
  }

  /** Bảng giá như thật + đơn resolve vào zone bang xa (do xưởng khác cùng tag khai). */
  private static FakeSupplierPrices statePrices() {
    return prices().zone("US_STATE");
  }

  // ----- Ca chưa có quy tắc -----

  @Test
  void kiệnVượt2kg_đánhDấuThiếuGiáChứKhôngLấyBậcCuối() {
    // 120g × 17 = 2040g > 2000g.
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "G1", "acc", "ACC", 17, ShippingMethod.EXPRESS)),
                prices(),
                NO_TAX)
            .get(0);

    assertThat(r.priced()).isFalse();
    assertThat(r.missingReason()).contains("2kg");
  }

  @Test
  void thiếuCânTrongBảngGiá_đánhDấuThiếuGiá() {
    FakeSupplierPrices noWeight =
        new FakeSupplierPrices().zone("US").blank("acc", "4.70"); // không khai weight

    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "G1", "acc", "ACC", 2, ShippingMethod.EXPRESS)),
                noWeight,
                NO_TAX)
            .get(0);

    assertThat(r.priced()).isFalse();
    assertThat(r.missingReason()).contains("Weight");
  }

  @Test
  void khôngThuThuế_kểCảĐơnEuVàThuếNhậpKhẩuĐãGắnSẵn() {
    SupplierTaxOrderInfo euOrder =
        new SupplierTaxOrderInfo(new BigDecimal("0.19"), true, false, false);
    SupplierCostLine deLine =
        new SupplierCostLine(
            "l1",
            "OD1",
            "PK1",
            "G1",
            "shoe",
            "loc-xufa",
            1,
            new SupplierCostSides(1, 0, 0),
            SupplierCostServices.NONE,
            "Germany",
            null,
            ShippingMethod.STANDARD,
            new SupplierTaxLineInfo(PAID_AT, false, false, false, true, new BigDecimal("3.00")),
            "FWHCWL");

    SupplierCostLineResult r = calc.calculate(List.of(deLine), prices().zone("WW"), euOrder).get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
  }

  @Test
  void thiếuGiáPhôi_đánhDấuKhôngTínhĐược() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "G1", "v-unknown", "ACC", 1, ShippingMethod.STANDARD)),
                prices(),
                NO_TAX)
            .get(0);

    assertThat(r.priced()).isFalse();
    assertThat(r.missingReason()).contains("giá trả sup");
  }
}
