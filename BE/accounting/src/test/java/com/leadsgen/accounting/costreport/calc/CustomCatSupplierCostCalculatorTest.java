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
 * CustomCat (tag Barnett): giá label vào CỘT SHIP (cột label luôn 0) · sản phẩm thường tính ship
 * theo luật chuẩn · KHÔNG VAT/IOSS, chỉ thuế nhập khẩu. Số lấy theo bảng giá thật: label {@code
 * 0.50 / 0.00}.
 */
class CustomCatSupplierCostCalculatorTest {

  private static final SupplierTaxOrderInfo NO_TAX = SupplierTaxOrderInfo.noTax();
  private static final LocalDateTime PAID_AT = LocalDateTime.of(2026, 8, 1, 0, 0);

  private final CustomCatSupplierCostCalculator calc = new CustomCatSupplierCostCalculator();

  private static SupplierCostLine line(
      String key, String packageId, String variantId, int qty, String country, String surcharge) {
    return new SupplierCostLine(
        key,
        "OD1",
        packageId,
        "G|" + packageId,
        variantId,
        "loc-customcat",
        qty,
        new SupplierCostSides(1, 0, 0),
        SupplierCostServices.NONE,
        country,
        null,
        ShippingMethod.STANDARD,
        new SupplierTaxLineInfo(PAID_AT, false, false, false, true, new BigDecimal(surcharge)));
  }

  /** Dòng ship vào một BANG của Mỹ — bang quyết định có sale tax hay không. */
  private static SupplierCostLine lineToState(String variantId, String addState) {
    return new SupplierCostLine(
        "l1",
        "OD1",
        "PK1",
        "G|PK1",
        variantId,
        "loc-customcat",
        1,
        new SupplierCostSides(1, 0, 0),
        SupplierCostServices.NONE,
        "US",
        addState,
        ShippingMethod.STANDARD,
        new SupplierTaxLineInfo(PAID_AT, false, false, false, true, BigDecimal.ZERO));
  }

  private static Map<String, SupplierCostLineResult> byKey(List<SupplierCostLineResult> rows) {
    return rows.stream()
        .collect(Collectors.toMap(SupplierCostLineResult::lineKey, Function.identity()));
  }

  /**
   * v1 = SKU order-with-label (có giá label, KHÔNG có giá ship); v2 = sản phẩm thường (có ship).
   */
  private static FakeSupplierPrices prices() {
    return new FakeSupplierPrices()
        .zone("US")
        .blank("v1", "8.30")
        .blank("v2", "8.30")
        .print("v1", SupplierFeeTypes.FRONT_PRINT, "1.00")
        .print("v2", SupplierFeeTypes.FRONT_PRINT, "1.00")
        .addon("v1", SupplierFeeTypes.ORDER_WITH_LABEL, "0.50", "0.00")
        .ship("v2", ShippingMethod.STANDARD, "US", "4.75", "1.50");
  }

  @Test
  void tagLàBarnett_khôngPhảiTênHiểnThịCustomCat() {
    assertThat(calc.workshopTag()).isEqualTo("Barnett");
  }

  @Test
  void skuOrderWithLabel_giáLabelVàoCộtShip_cộtLabelBằngKhông() {
    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "PK1", "v1", 1, "US", "0")), prices(), NO_TAX).get(0);

    assertThat(r.baseCost()).isEqualByComparingTo("9.30"); // 8.30 + 1.00, KHÔNG có khoản label
    // Nhóm này không khai giá ship nên cột ship ra đúng giá label.
    assertThat(r.shippingFee()).isEqualByComparingTo("0.50");
    assertThat(r.labelFee()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("9.80");
  }

  @Test
  void giáLabelThuMộtLầnMỗiPackage_khôngNhânQty() {
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "PK1", "v1", 3, "US", "0"),
            line("l2", "PK1", "v1", 1, "US", "0"),
            line("l3", "PK2", "v1", 1, "US", "0"));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices(), NO_TAX));

    assertThat(rows.get("l1").shippingFee()).isEqualByComparingTo("0.50");
    assertThat(rows.get("l1").baseCost()).isEqualByComparingTo("27.90"); // 9.30 × 3, base sạch
    assertThat(rows.get("l2").shippingFee()).isEqualByComparingTo("0.00"); // cùng package
    assertThat(rows.get("l3").shippingFee()).isEqualByComparingTo("0.50"); // package khác → thu lại
  }

  @Test
  void sảnPhẩmThường_tínhShipBìnhThường_khôngCóKhoảnLabel() {
    List<SupplierCostLine> lines =
        List.of(line("l1", "PK1", "v2", 1, "US", "0"), line("l2", "PK1", "v2", 1, "US", "0"));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices(), NO_TAX));

    assertThat(rows.get("l1").baseCost()).isEqualByComparingTo("9.30"); // không có khoản label
    assertThat(rows.get("l1").shippingFee()).isEqualByComparingTo("4.75");
    assertThat(rows.get("l2").shippingFee()).isEqualByComparingTo("1.50");
    assertThat(rows.get("l1").labelFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void packageTrộnHaiNhóm_mỗiDòngĂnĐúngKhoảnCủaMình() {
    List<SupplierCostLine> lines =
        List.of(line("l1", "PK1", "v1", 1, "US", "0"), line("l2", "PK1", "v2", 1, "US", "0"));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, prices(), NO_TAX));

    // Dòng order-with-label: ship = giá label 0.50. Dòng thường: ship = giá bảng giá 4.75.
    assertThat(rows.get("l1").baseCost()).isEqualByComparingTo("9.30");
    assertThat(rows.get("l1").shippingFee()).isEqualByComparingTo("0.50");
    assertThat(rows.get("l2").baseCost()).isEqualByComparingTo("9.30");
    assertThat(rows.get("l2").shippingFee()).isEqualByComparingTo("4.75");
  }

  @Test
  void khôngThuVatIoss_dùĐơnShipVàoEu() {
    SupplierTaxOrderInfo euOrder =
        new SupplierTaxOrderInfo(new BigDecimal("0.19"), true, false, false);

    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "PK1", "v2", 1, "Germany", "0")), prices(), euOrder)
            .get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
  }

  /**
   * Sale tax Mỹ: CHỈ bang Hawaii, 4.5% × (base + ship) — cùng công thức RVPrint, khác danh sách
   * bang. base 9.30 (8.30 + 1.00 phí in) + ship 4.75 = 14.05 → 0.63.
   */
  @Test
  void bangHawaii_thuSaleTax45PhầnTrăm() {
    SupplierCostLineResult r =
        calc.calculate(List.of(lineToState("v2", "HI")), prices(), NO_TAX).get(0);

    assertThat(r.baseCost()).isEqualByComparingTo("9.30");
    assertThat(r.shippingFee()).isEqualByComparingTo("4.75");
    assertThat(r.taxCost()).isEqualByComparingTo("0.63");
  }

  /** Hai bang có thuế của RVPrint KHÔNG áp cho xưởng này. */
  @Test
  void bangNyVàMd_khôngThuSaleTax() {
    assertThat(calc.calculate(List.of(lineToState("v2", "NY")), prices(), NO_TAX).get(0).taxCost())
        .isEqualByComparingTo("0.00");
    assertThat(calc.calculate(List.of(lineToState("v2", "MD")), prices(), NO_TAX).get(0).taxCost())
        .isEqualByComparingTo("0.00");
  }

  /** Xưởng CHỈ thu sale tax: thuế nhập khẩu tầng điều phối gắn sẵn cũng KHÔNG được thu. */
  @Test
  void hawaiiCóThuếNhậpKhẩuGắnSẵn_vẫnChỉThuSaleTax() {
    SupplierCostLine line =
        new SupplierCostLine(
            "l1",
            "OD1",
            "PK1",
            "G|PK1",
            "v2",
            "loc-customcat",
            1,
            new SupplierCostSides(1, 0, 0),
            SupplierCostServices.NONE,
            "US",
            "HI",
            ShippingMethod.STANDARD,
            new SupplierTaxLineInfo(PAID_AT, false, false, false, true, new BigDecimal("3.00")));

    SupplierCostLineResult r = calc.calculate(List.of(line), prices(), NO_TAX).get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.63"); // chỉ sale tax, bỏ 3.00 nhập khẩu
  }

  /** Không thu thuế nhập khẩu nữa — nghiệp vụ chốt xưởng chỉ thu sale tax Mỹ. */
  @Test
  void khôngThuThuếNhậpKhẩu_dùSkuCóCấuHình() {
    SupplierCostLineResult r =
        calc.calculate(List.of(line("l1", "PK1", "v2", 1, "Germany", "3.00")), prices(), NO_TAX)
            .get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
  }

  @Test
  void dòngThiếuGiáPhôi_khôngNhétGiáLabelVàoShip() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "v-unknown", 1, "US", "0")),
                new FakeSupplierPrices()
                    .addon("v-unknown", SupplierFeeTypes.ORDER_WITH_LABEL, "0.50", "0.00"),
                NO_TAX)
            .get(0);

    assertThat(r.priced()).isFalse();
    assertThat(r.shippingFee()).isEqualByComparingTo("0");
    assertThat(r.total()).isEqualByComparingTo("0");
  }
}
