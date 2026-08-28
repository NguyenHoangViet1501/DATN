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
 * Nevis (Tshirt and Sons, UK): base ra base · ship chỉ có giá {@code C_GB} · KHÔNG có label · thuế
 * CHỈ của UK (đơn EU và nước khác = 0).
 *
 * <p>Số theo bảng giá thật: blank 0.54–13.07, {@code FRONT_PRINT} 2.63–4.99, {@code BACK_PRINT}
 * 4.73–4.99, {@code INSIDE_NECK_LABEL} 1.31; ship {@code STANDARD} 3.91 / {@code EXPRESS} 7.05, cột
 * adding để TRỐNG.
 */
class NevisSupplierCostCalculatorTest {

  private static final SupplierTaxOrderInfo NO_TAX = SupplierTaxOrderInfo.noTax();
  private static final LocalDateTime PAID_AT = LocalDateTime.of(2026, 8, 1, 0, 0);
  private static final BigDecimal UK_RATE = new BigDecimal("0.20");

  private final NevisSupplierCostCalculator calc = new NevisSupplierCostCalculator();

  /** Dòng của xưởng UK: {@code workshopInUk = true} như context nạp từ cờ {@code locations.uk}. */
  private static SupplierCostLine line(
      String key, String packageId, String country, int qty, ShippingMethod method) {
    return new SupplierCostLine(
        key,
        "OD1",
        packageId,
        "G|" + packageId,
        "v1",
        "loc-tshirt-and-sons",
        qty,
        new SupplierCostSides(1, 0, 0),
        SupplierCostServices.NONE,
        country,
        null,
        method,
        new SupplierTaxLineInfo(PAID_AT, false, true, false, true, BigDecimal.ZERO));
  }

  private static Map<String, SupplierCostLineResult> byKey(List<SupplierCostLineResult> rows) {
    return rows.stream()
        .collect(Collectors.toMap(SupplierCostLineResult::lineKey, Function.identity()));
  }

  /** Bảng giá thật: phôi + phí in, ship CHỈ có zone C_GB, adding để trống. */
  private static FakeSupplierPrices ukPrices() {
    return new FakeSupplierPrices()
        .zone("C_GB")
        .blank("v1", "5.00")
        .print("v1", SupplierFeeTypes.FRONT_PRINT, "2.63")
        .print("v1", SupplierFeeTypes.BACK_PRINT, "4.73")
        .ship("v1", ShippingMethod.STANDARD, "C_GB", "3.91", null)
        .ship("v1", ShippingMethod.EXPRESS, "C_GB", "7.05", null);
  }

  @Test
  void tagLàNevis() {
    assertThat(calc.workshopTag()).isEqualTo("Nevis");
  }

  @Test
  void đơnUk_baseRaBase_shipRaShip_taxLàVatUk() {
    SupplierTaxOrderInfo ukOrder = new SupplierTaxOrderInfo(UK_RATE, false, true, false);

    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "United Kingdom", 2, ShippingMethod.STANDARD)),
                ukPrices(),
                ukOrder)
            .get(0);

    assertThat(r.printFee()).isEqualByComparingTo("2.63");
    assertThat(r.baseCost()).isEqualByComparingTo("15.26"); // (5.00 + 2.63) × 2
    assertThat(r.shippingFee()).isEqualByComparingTo("3.91"); // adding trống → 1 lần/shipment
    assertThat(r.labelFee()).isEqualByComparingTo("0.00");
    // VAT UK 20% × (base + ship) = 0.20 × 19.17.
    assertThat(r.taxCost()).isEqualByComparingTo("3.83");
    assertThat(r.total()).isEqualByComparingTo("23.00");
  }

  @Test
  void inHaiMặt_tínhPhíCảHaiMặtTheoĐúngLoại() {
    SupplierCostLine twoSides =
        new SupplierCostLine(
            "l1",
            "OD1",
            "PK1",
            "G|PK1",
            "v1",
            "loc-tshirt-and-sons",
            1,
            new SupplierCostSides(1, 1, 0),
            SupplierCostServices.NONE,
            "United Kingdom",
            null,
            ShippingMethod.STANDARD,
            new SupplierTaxLineInfo(PAID_AT, false, true, false, true, BigDecimal.ZERO));

    SupplierCostLineResult r = calc.calculate(List.of(twoSides), ukPrices(), NO_TAX).get(0);

    assertThat(r.printFee()).isEqualByComparingTo("7.36"); // 2.63 + 4.73
    assertThat(r.baseCost()).isEqualByComparingTo("12.36");
  }

  @Test
  void shipExpress_dùngGiáExpress() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "United Kingdom", 1, ShippingMethod.EXPRESS)),
                ukPrices(),
                NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("7.05");
  }

  @Test
  void shipThuMộtLầnMỗiShipment_vìAddingĐểTrống() {
    List<SupplierCostLine> lines =
        List.of(
            line("l1", "PK1", "United Kingdom", 1, ShippingMethod.STANDARD),
            line("l2", "PK1", "United Kingdom", 3, ShippingMethod.STANDARD));

    Map<String, SupplierCostLineResult> rows = byKey(calc.calculate(lines, ukPrices(), NO_TAX));

    assertThat(rows.get("l1").shippingFee()).isEqualByComparingTo("3.91");
    assertThat(rows.get("l2").shippingFee()).isEqualByComparingTo("0.00");
  }

  @Test
  void zoneKhôngKhaiGiá_thìShipBằngKhông() {
    // Bảng giá chỉ có C_GB; đơn ngoài UK ra zone khác → tra không ra, KHÔNG fallback sang giá UK.
    FakeSupplierPrices ww = ukPrices().zone("WW");

    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "Germany", 1, ShippingMethod.STANDARD)), ww, NO_TAX)
            .get(0);

    assertThat(r.shippingFee()).isEqualByComparingTo("0.00");
    assertThat(r.baseCost()).isEqualByComparingTo("7.63");
  }

  /** Đơn EU: khoản IOSS thu hộ seller, KHÔNG phải tiền trả xưởng → tax 0. */
  @Test
  void đơnEu_khôngThuThuế() {
    SupplierTaxOrderInfo euOrder =
        new SupplierTaxOrderInfo(new BigDecimal("0.19"), true, false, false);

    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "Germany", 1, ShippingMethod.STANDARD)),
                ukPrices().zone("WW"),
                euOrder)
            .get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
    assertThat(r.total()).isEqualByComparingTo("7.63");
  }

  @Test
  void đơnNgoàiEuVàUk_khôngThuThuế() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "Australia", 1, ShippingMethod.STANDARD)),
                ukPrices().zone("WW"),
                NO_TAX)
            .get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
  }

  /** Seller được duyệt miễn VAT thì đơn UK cũng không thu — dùng chung luật của doanh thu. */
  @Test
  void sellerMiễnVat_đơnUkKhôngThuThuế() {
    SupplierTaxOrderInfo exempt = new SupplierTaxOrderInfo(UK_RATE, false, true, true);

    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "United Kingdom", 1, ShippingMethod.STANDARD)),
                ukPrices(),
                exempt)
            .get(0);

    assertThat(r.taxCost()).isEqualByComparingTo("0.00");
  }

  /** Bảng giá chưa khai label; khai rồi thì nhánh chuẩn tính ngay, không phải sửa code. */
  @Test
  void khaiGiáLabel_thìNhánhChuẩnTínhNgay() {
    FakeSupplierPrices withLabel =
        ukPrices().addon("v1", SupplierFeeTypes.ORDER_WITH_LABEL, "0.50", "0.00");
    SupplierCostLine labelled =
        new SupplierCostLine(
            "l1",
            "OD1",
            "PK1",
            "G|PK1",
            "v1",
            "loc-tshirt-and-sons",
            1,
            new SupplierCostSides(1, 0, 0),
            new SupplierCostServices(false, true, false),
            "United Kingdom",
            null,
            ShippingMethod.STANDARD,
            new SupplierTaxLineInfo(PAID_AT, false, true, false, true, BigDecimal.ZERO));

    SupplierCostLineResult r = calc.calculate(List.of(labelled), withLabel, NO_TAX).get(0);

    assertThat(r.labelFee()).isEqualByComparingTo("0.50");
  }

  @Test
  void thiếuGiáPhôi_đánhDấuKhôngTínhĐược() {
    SupplierCostLineResult r =
        calc.calculate(
                List.of(line("l1", "PK1", "United Kingdom", 1, ShippingMethod.STANDARD)),
                new FakeSupplierPrices().zone("C_GB"),
                NO_TAX)
            .get(0);

    assertThat(r.priced()).isFalse();
    assertThat(r.missingReason()).contains("giá trả sup");
  }
}
