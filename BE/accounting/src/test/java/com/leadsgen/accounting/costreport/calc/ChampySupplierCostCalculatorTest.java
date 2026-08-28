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
 * Champy (khoá tra = TÊN location, tag là China): base ra base · ship ra ship theo nhóm nước ·
 * label ra CỘT LABEL · KHÔNG tính thuế. Số theo bảng giá thật: blank 4.86–8.10, ship {@code C_CN}
 * 0.00 · châu Á 3.90 · EU 6.60 · US 7.30 · US_STATE 10.30, chỉ có method STANDARD.
 */
class ChampySupplierCostCalculatorTest {

  private static final SupplierTaxOrderInfo NO_TAX = SupplierTaxOrderInfo.noTax();
  private static final LocalDateTime PAID_AT = LocalDateTime.of(2026, 8, 1, 0, 0);
  private static final String ASIA = "C_HK_ID_JP_KP_MO_MY_PH_SG_TH_TW_VN";

  private final ChampySupplierCostCalculator calc = new ChampySupplierCostCalculator();

  private static SupplierCostLine line(
      String key,
      String packageId,
      int qty,
      ShippingMethod method,
      String country,
      String surcharge) {
    return new SupplierCostLine(
        key,
        "OD1",
        packageId,
        "G|" + packageId,
        "v1",
        "loc-champy",
        qty,
        new SupplierCostSides(1, 0, 0),
        SupplierCostServices.NONE,
        country,
        null,
        method,
        new SupplierTaxLineInfo(PAID_AT, false, false, false, true, new BigDecimal(surcharge)));
  }

  private static Map<String, SupplierCostLineResult> byKey(List<SupplierCostLineResult> rows) {
    return rows.stream()
        .collect(Collectors.toMap(SupplierCostLineResult::lineKey, Function.identity()));
  }

  /** Bảng giá thật: chỉ có Blank price, mọi cột mặt in đều "Na" (hàng in toàn phần). */
  private static FakeSupplierPrices prices(String zone) {
    return new FakeSupplierPrices()
        .zone(zone)
        .blank("v1", "9.72")
        .ship("v1", ShippingMethod.STANDARD, "US", "7.30", "3.65")
        .ship("v1", ShippingMethod.STANDARD, "US_STATE", "10.30", "5.15")
        .ship("v1", ShippingMethod.STANDARD, ASIA, "3.90", "1.95")
        .ship("v1", ShippingMethod.STANDARD, "C_CN", "0.00", "0.00")
        .ship("v1", ShippingMethod.STANDARD, "WW", "10.30", "5.15");
  }

  @Test
  void khoáTraLàTênLocationChứKhôngPhảiTagChina() {
    assertThat(calc.workshopTag()).isEqualTo("Champy");
  }

  @Test
  void baseChỉGồmBlank_shipRaShip_khôngThuThuế() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", 2, ShippingMethod.STANDARD, "US", "0")),
                prices("US"),
                NO_TAX)
            .get(0);

    assertThat(r.printFee()).isEqualByComparingTo("0.00"); // bảng giá không khai mặt in
    assertThat(r.baseCost()).isEqualByComparingTo("19.44"); // 9.72 × 2
    assertThat(r.shippingFee()).isEqualByComparingTo("10.95"); // first 7.30 + adding 3.65
    assertThat(r.labelFee()).isEqualByComparingTo("0.00");
    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("30.39");
  }

  /** Bảng giá khai mặt in thì base ăn ngay — nhánh chuẩn vẫn chạy, không bị khoá cứng. */
  @Test
  void xưởngKhaiThêmMặtIn_thìBaseĂnNgay() {
    FakeSupplierPrices withPrint = prices("US").print("v1", SupplierFeeTypes.FRONT_PRINT, "1.50");

    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", 1, ShippingMethod.STANDARD, "US", "0")),
                withPrint,
                NO_TAX)
            .get(0);

    assertThat(r.printFee()).isEqualByComparingTo("1.50");
    assertThat(r.baseCost()).isEqualByComparingTo("11.22");
  }

  /** Zone nhóm nước: đơn Nhật phải ăn giá nhóm châu Á, KHÔNG rơi về WW. */
  @Test
  void đơnNhómChâuÁ_ănGiáNhómChứKhôngPhảiWw() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", 1, ShippingMethod.STANDARD, "Japan", "0")),
                prices(ASIA),
                NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("3.90");
  }

  /** Bang xa của Mỹ có giá riêng, khác US đất liền (7.30) — đây là ca từng bị đè giá. */
  @Test
  void đơnBangXaCủaMỹ_ănGiáUsState() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", 1, ShippingMethod.STANDARD, "US", "0")),
                prices("US_STATE"),
                NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("10.30");
  }

  /** Nội địa Trung Quốc xưởng khai 0.00 — có giá thật, khác với "không khai". */
  @Test
  void đơnNộiĐịaTrungQuốc_shipBằngKhôngTheoBảngGiá() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", 1, ShippingMethod.STANDARD, "China", "0")),
                prices("C_CN"),
                NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("9.72");
  }

  @Test
  void methodKhôngKhaiGiá_thìShipBằngKhông() {
    // Bảng giá chỉ có STANDARD; Economy/Express/Priority Express đều "Na".
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", 1, ShippingMethod.EXPRESS, "US", "0")),
                prices("US"),
                NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void shipThuMộtLầnMỗiShipment() {
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "PK1", 1, ShippingMethod.STANDARD, "US", "0"),
            line("l2", "PK1", 1, ShippingMethod.STANDARD, "US", "0"));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices("US"), NO_TAX));

    assertThat(rows.get("l1").shippingFee()).isEqualByComparingTo("7.30");
    assertThat(rows.get("l2").shippingFee()).isEqualByComparingTo("3.65");
  }

  /** Bảng giá chưa khai label; khi khai thì vào ĐÚNG cột label, 1 lần / package. */
  @Test
  void khaiGiáLabel_thìVàoCộtLabelMộtLầnMỗiPackage() {
    FakeSupplierPrices withLabel =
        prices("US").addon("v1", SupplierFeeTypes.ORDER_WITH_LABEL, "0.35", "0.00");
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "PK1", 2, ShippingMethod.STANDARD, "US", "0"),
            line("l2", "PK2", 1, ShippingMethod.STANDARD, "US", "0"));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, withLabel, NO_TAX));

    assertThat(rows.get("l1").labelFee()).isEqualByComparingTo("0.35");
    assertThat(rows.get("l2").labelFee()).isEqualByComparingTo("0.35");
    assertThat(rows.get("l1").baseCost()).isEqualByComparingTo("19.44");
  }

  /** Xưởng ở Trung Quốc: đơn EU không thu VAT/IOSS, thuế nhập khẩu gắn sẵn cũng bỏ. */
  @Test
  void khôngThuThuế_kểCảĐơnEuVàThuếNhậpKhẩuĐãGắnSẵn() {
    SupplierTaxOrderInfo euOrder =
        new SupplierTaxOrderInfo(new BigDecimal("0.19"), true, false, false);
    SupplierCostLine deLine = line("l1", "PK1", 1, ShippingMethod.STANDARD, "Germany", "3.00");

    SupplierCostLineResult r = calc.calculate(List.of(deLine), prices("WW"), euOrder).get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.shippingFee()).isEqualByComparingTo("10.30");
    assertThat(r.total()).isEqualByComparingTo("20.02");
  }

  @Test
  void thiếuGiáPhôi_đánhDấuKhôngTínhĐược() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", 1, ShippingMethod.STANDARD, "US", "0")),
                new FakeSupplierPrices().zone("US"),
                NO_TAX)
            .get(0);

    assertThat(r.priced()).isFalse();
    assertThat(r.missingReason()).contains("giá trả sup");
  }
}
