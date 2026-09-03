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
 * GearLaunch (tag Spire): base ra base · ship ra ship · label ra label · KHÔNG thu thuế nào (không
 * VAT/IOSS vì xưởng ở US, và nghiệp vụ chốt cũng không thu thuế nhập khẩu).
 */
class GearLaunchSupplierCostCalculatorTest {

  private static final SupplierTaxOrderInfo NO_TAX = SupplierTaxOrderInfo.noTax();
  private static final LocalDateTime PAID_AT = LocalDateTime.of(2026, 8, 1, 0, 0);

  private final GearLaunchSupplierCostCalculator calc = new GearLaunchSupplierCostCalculator();

  /** Dòng của xưởng; {@code importSurcharge} là khoản tầng điều phối đã chốt sẵn cho package. */
  private static SupplierCostLine line(
      String key,
      String packageId,
      String country,
      int qty,
      SupplierCostServices services,
      String importSurcharge) {
    return new SupplierCostLine(
        key,
        "OD1",
        packageId,
        "G|" + packageId,
        "v1",
        "loc-gearlaunch",
        qty,
        new SupplierCostSides(1, 0, 0),
        services,
        country,
        null,
        ShippingMethod.STANDARD,
        new SupplierTaxLineInfo(
            PAID_AT, false, false, false, true, new BigDecimal(importSurcharge)));
  }

  private static Map<String, SupplierCostLineResult> byKey(List<SupplierCostLineResult> rows) {
    return rows.stream()
        .collect(Collectors.toMap(SupplierCostLineResult::lineKey, Function.identity()));
  }

  private static FakeSupplierPrices prices() {
    return new FakeSupplierPrices()
        .zone("US")
        .blank("v1", "8.00")
        .print("v1", SupplierFeeTypes.FRONT_PRINT, "2.00")
        .ship("v1", ShippingMethod.STANDARD, "US", "4.50", "1.20");
  }

  @Test
  void tagLàSpire_khôngPhảiTênHiểnThịGearLaunch() {
    assertThat(calc.workshopTag()).isEqualTo("Spire");
  }

  @Test
  void baseRaBase_shipRaShip() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "US", 2, SupplierCostServices.NONE, "0")),
                prices(),
                NO_TAX)
            .get(0);

    assertThat(r.printFee()).isEqualByComparingTo("2.00");
    assertThat(r.baseCost()).isEqualByComparingTo("20.00"); // (8.00 + 2.00) × 2
    assertThat(r.shippingFee()).isEqualByComparingTo("5.70"); // first 4.50 + adding 1.20
    assertThat(r.labelFee()).isEqualByComparingTo("0.00");
    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("25.70");
  }

  @Test
  void shipThuMộtLầnMỗiShipment() {
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "PK1", "US", 1, SupplierCostServices.NONE, "0"),
            line("l2", "PK1", "US", 1, SupplierCostServices.NONE, "0"));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices(), NO_TAX));

    assertThat(rows.get("l1").shippingFee()).isEqualByComparingTo("4.50");
    assertThat(rows.get("l2").shippingFee()).isEqualByComparingTo("1.20");
  }

  @Test
  void methodHoặcZoneKhôngKhaiGiá_thìShipBằngKhông() {
    FakeSupplierPrices ww = prices().zone("WW");

    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "Germany", 1, SupplierCostServices.NONE, "0")),
                ww,
                NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void labelRaLabel_theoLuậtChuẩnKhiReportBậtDịchVụ() {
    FakeSupplierPrices prices =
        prices().addon("v1", SupplierFeeTypes.ORDER_WITH_LABEL, "0.50", "0.25");
    SupplierCostLine withLabel =
        line("l1", "PK1", "US", 2, new SupplierCostServices(false, true, false), "0");

    SupplierCostLineResult r = calc.calculate(List.of(withLabel), prices, NO_TAX).get(0);

    assertThat(r.labelFee()).isEqualByComparingTo("0.75"); // 0.50 + 0.25×(2−1)
    assertThat(r.baseCost()).isEqualByComparingTo("20.00"); // label KHÔNG cộng vào base
  }

  /**
   * Cấu hình thuế nhập khẩu của xưởng vẫn còn trong DB ({@code 3.00 / package} đơn EU) và tầng điều
   * phối vẫn gắn vào dòng, nhưng giá vốn KHÔNG thu — nghiệp vụ chốt vậy.
   */
  @Test
  void khôngThuThuếNhậpKhẩu_dùTầngĐiềuPhốiĐãGắnSẵn() {
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "PK1", "Germany", 1, SupplierCostServices.NONE, "3.00"),
            line("l2", "PK1", "Germany", 1, SupplierCostServices.NONE, "0"));

    Map<String, SupplierCostLineResult> rows =
        byKey(calc.calculate(lines, prices().zone("WW"), NO_TAX));

    assertThat(rows.get("l1").taxCost()).isEqualByComparingTo("0.00");
    assertThat(rows.get("l2").taxCost()).isEqualByComparingTo("0.00");
  }

  @Test
  void khôngThuVatIoss_dùĐơnShipVàoEu() {
    // Đơn EU, xưởng ngoài EU → công thức chuẩn sẽ vào nhánh IOSS và thu VAT; xưởng này thì KHÔNG,
    // và cũng không thu cả khoản nhập khẩu 3.00 đã gắn vào dòng.
    SupplierTaxOrderInfo euOrder =
        new SupplierTaxOrderInfo(new BigDecimal("0.19"), true, false, false);
    SupplierCostLine deLine = line("l1", "PK1", "Germany", 1, SupplierCostServices.NONE, "3.00");

    SupplierCostLineResult r = calc.calculate(List.of(deLine), prices().zone("WW"), euOrder).get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("10.00"); // chỉ base 10.00, ship 0
  }

  @Test
  void thiếuGiáPhôi_đánhDấuKhôngTínhĐược() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "US", 1, SupplierCostServices.NONE, "3.00")),
                new FakeSupplierPrices(),
                NO_TAX)
            .get(0);

    assertThat(r.priced()).isFalse();
    assertThat(r.missingReason()).contains("giá trả sup");
    assertThat(r.taxCost()).isEqualByComparingTo("0");
  }
}
