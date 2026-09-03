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
 * Beeful VN (tag Truong Son): bảng giá CHỈ có Blank Price nên chỉ ra base, ship / label / tax đều
 * 0. Số theo bảng giá thật: blank 9.10–33.58 (333 variant), không cột mặt in / ship / label nào.
 */
class TruongSonSupplierCostCalculatorTest {

  private static final SupplierTaxOrderInfo NO_TAX = SupplierTaxOrderInfo.noTax();
  private static final LocalDateTime PAID_AT = LocalDateTime.of(2026, 8, 1, 0, 0);

  private final TruongSonSupplierCostCalculator calc = new TruongSonSupplierCostCalculator();

  private static SupplierCostLine line(
      String key, String packageId, int qty, String country, String surcharge) {
    return new SupplierCostLine(
        key,
        "OD1",
        packageId,
        "G|" + packageId,
        "v1",
        "loc-beeful-vn",
        qty,
        new SupplierCostSides(1, 0, 0),
        SupplierCostServices.NONE,
        country,
        null,
        ShippingMethod.STANDARD,
        new SupplierTaxLineInfo(PAID_AT, false, false, false, true, new BigDecimal(surcharge)));
  }

  private static Map<String, SupplierCostLineResult> byKey(List<SupplierCostLineResult> rows) {
    return rows.stream()
        .collect(Collectors.toMap(SupplierCostLineResult::lineKey, Function.identity()));
  }

  /** Bảng giá thật của xưởng: CHỈ có blank price. */
  private static FakeSupplierPrices prices() {
    return new FakeSupplierPrices().zone("US").blank("v1", "9.10");
  }

  @Test
  void tagLàTruongSon() {
    assertThat(calc.workshopTag()).isEqualTo("Truong Son");
  }

  @Test
  void chỉTínhBase_shipLabelTaxĐềuBằngKhông() {
    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "PK1", 2, "United States", "0")), prices(), NO_TAX)
            .get(0);

    assertThat(r.printFee()).isEqualByComparingTo("0.00"); // bảng giá không khai mặt in
    assertThat(r.baseCost()).isEqualByComparingTo("18.20"); // 9.10 × 2
    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
    assertThat(r.labelFee()).isEqualByComparingTo("0.00");
    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("18.20");
  }

  /** Đơn nhiều mặt in vẫn chỉ ra base vì bảng giá chưa khai phí mặt nào. */
  @Test
  void đơnNhiềuMặtIn_khôngPhátSinhPhíVìBảngGiáChưaKhai() {
    SupplierCostLine manySides =
        new SupplierCostLine(
            "l1",
            "OD1",
            "PK1",
            "G|PK1",
            "v1",
            "loc-beeful-vn",
            1,
            new SupplierCostSides(1, 1, 2),
            SupplierCostServices.NONE,
            "United States",
            null,
            ShippingMethod.STANDARD,
            new SupplierTaxLineInfo(PAID_AT, false, false, false, true, BigDecimal.ZERO));

    SupplierCostLineResult r = calc.calculate(List.of(manySides), prices(), NO_TAX).get(0);

    assertThat(r.printFee()).isEqualByComparingTo("0.00");
    assertThat(r.baseCost()).isEqualByComparingTo("9.10");
  }

  /**
   * Ship / label bằng 0 vì DỮ LIỆU chưa có, không phải vì luật — xưởng khai thêm vào bảng giá là
   * tính được ngay, không phải sửa code.
   */
  @Test
  void xưởngKhaiThêmMặtInVàShip_thìTínhNgay() {
    FakeSupplierPrices richer =
        prices()
            .print("v1", SupplierFeeTypes.FRONT_PRINT, "1.20")
            .ship("v1", ShippingMethod.STANDARD, "US", "3.00", "1.50")
            .addon("v1", SupplierFeeTypes.ORDER_WITH_LABEL, "0.30", "0.00");

    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "PK1", 1, "United States", "0")), richer, NO_TAX).get(0);

    assertThat(r.baseCost()).isEqualByComparingTo("10.30"); // 9.10 + 1.20
    assertThat(r.shippingFee()).isEqualByComparingTo("3.00");
    assertThat(r.labelFee()).isEqualByComparingTo("0.30");
    assertThat(r.taxCost()).isEqualByComparingTo("0.00"); // thuế thì vẫn không thu
  }

  @Test
  void nhiềuDòngCùngPackage_mỗiDòngTựTínhBaseCủaMình() {
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "PK1", 1, "United States", "0"), line("l2", "PK1", 3, "United States", "0"));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices(), NO_TAX));

    assertThat(rows.get("l1").total()).isEqualByComparingTo("9.10");
    assertThat(rows.get("l2").total()).isEqualByComparingTo("27.30");
  }

  /** Xưởng ở Việt Nam: đơn EU không VAT/IOSS, thuế nhập khẩu gắn sẵn cũng bỏ. */
  @Test
  void khôngThuThuế_kểCảĐơnEuVàThuếNhậpKhẩuĐãGắnSẵn() {
    SupplierTaxOrderInfo euOrder =
        new SupplierTaxOrderInfo(new BigDecimal("0.19"), true, false, false);

    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", 1, "Germany", "3.00")), prices().zone("WW"), euOrder)
            .get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("9.10");
  }

  @Test
  void thiếuGiáPhôi_đánhDấuKhôngTínhĐược() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", 1, "United States", "0")),
                new FakeSupplierPrices().zone("US"),
                NO_TAX)
            .get(0);

    assertThat(r.priced()).isFalse();
    assertThat(r.missingReason()).contains("giá trả sup");
  }
}
