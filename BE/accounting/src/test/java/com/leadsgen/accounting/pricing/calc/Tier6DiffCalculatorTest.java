package com.leadsgen.accounting.pricing.calc;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.pricing.dto.OracleTier6Row;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Đối chiếu giá tier 6 Oracle với giá đang lưu — thuần tính toán nên dựng bằng {@code new}. */
class Tier6DiffCalculatorTest {

  private final Tier6DiffCalculator calculator = new Tier6DiffCalculator();

  private static OracleTier6Row oracleRow(String sku, String price) {
    return new OracleTier6Row(
        sku, "TS", "T-Shirt", "Apparel", "M", "Black", "SPS",
        price == null ? null : new BigDecimal(price));
  }

  private static VariantTier6Snapshot variant(String id, String sku, String currentPrice) {
    return new VariantTier6Snapshot(
        id, sku, "LOC1", currentPrice == null ? null : new BigDecimal(currentPrice));
  }

  @Test
  void phanLoaiDoiGiaThemMoiGiuNguyenVaSkuKhongKhop() {
    // Arrange
    List<OracleTier6Row> rows =
        List.of(
            oracleRow("SKU-CHANGED", "9.10"),
            oracleRow("SKU-ADDED", "5.00"),
            oracleRow("SKU-SAME", "8.50"),
            oracleRow("SKU-MISSING", "3.00"));
    Map<String, List<VariantTier6Snapshot>> variants =
        Map.of(
            "SKU-CHANGED", List.of(variant("v1", "SKU-CHANGED", "8.50")),
            "SKU-ADDED", List.of(variant("v2", "SKU-ADDED", null)),
            "SKU-SAME", List.of(variant("v3", "SKU-SAME", "8.50")));

    // Act
    Tier6Diff diff = calculator.diff(rows, variants);

    // Assert
    assertThat(diff.changed()).isEqualTo(1);
    assertThat(diff.added()).isEqualTo(1);
    assertThat(diff.unchanged()).isEqualTo(1);
    assertThat(diff.skuNotFound()).isEqualTo(1);
    // Dòng giữ nguyên KHÔNG được liệt kê (đó là phần chiếm gần hết 20k dòng Oracle).
    assertThat(diff.rows()).hasSize(3).noneMatch(r -> r.action() == Tier6DiffAction.UNCHANGED);
    assertThat(diff.rows())
        .filteredOn(r -> r.action() == Tier6DiffAction.CHANGED)
        .singleElement()
        .satisfies(
            r -> {
              assertThat(r.oldPrice()).isEqualByComparingTo("8.50");
              assertThat(r.newPrice()).isEqualByComparingTo("9.10");
              assertThat(r.variantId()).isEqualTo("v1");
            });
  }

  @Test
  void giaBangNhauKhacScaleThiVanLaGiuNguyen() {
    Tier6Diff diff =
        calculator.diff(
            List.of(oracleRow("SKU-1", "8.5")),
            Map.of("SKU-1", List.of(variant("v1", "SKU-1", "8.50"))));

    assertThat(diff.unchanged()).isEqualTo(1);
    assertThat(diff.rows()).isEmpty();
  }

  @Test
  void moiVariantCungSkuDeuDuocDoiChieu() {
    Tier6Diff diff =
        calculator.diff(
            List.of(oracleRow("SKU-1", "9.00")),
            Map.of(
                "SKU-1",
                List.of(variant("v1", "SKU-1", "8.00"), variant("v2", "SKU-1", null))));

    assertThat(diff.changed()).isEqualTo(1);
    assertThat(diff.added()).isEqualTo(1);
    assertThat(diff.rows()).hasSize(2);
  }

  @Test
  void dongTrungSkuThiDongSauGhiDeVaDongThieuGiaBiBoQua() {
    List<OracleTier6Row> rows =
        List.of(
            oracleRow("SKU-1", "7.00"),
            oracleRow("SKU-1", "9.00"),
            oracleRow("SKU-2", null),
            oracleRow(null, "4.00"));

    Tier6Diff diff =
        calculator.diff(rows, Map.of("SKU-1", List.of(variant("v1", "SKU-1", "8.00"))));

    assertThat(diff.rowsTotal()).isEqualTo(4);
    assertThat(diff.skusTotal()).isEqualTo(1);
    assertThat(diff.rowsSkipped()).isEqualTo(2);
    assertThat(diff.rows()).singleElement().satisfies(r -> assertThat(r.newPrice()).isEqualByComparingTo("9.00"));
  }

  @Test
  void pricesBySkuGomTrungVaLamTronGiongLucApGia() {
    Map<String, BigDecimal> prices =
        calculator.pricesBySku(
            List.of(oracleRow("SKU-1", "7.005"), oracleRow("SKU-2", null), oracleRow("SKU-1", "9.004")));

    assertThat(prices).hasSize(1);
    assertThat(prices.get("SKU-1")).isEqualByComparingTo("9.00");
    assertThat(calculator.countSkipped(List.of(oracleRow("SKU-2", null)))).isEqualTo(1);
  }
}
