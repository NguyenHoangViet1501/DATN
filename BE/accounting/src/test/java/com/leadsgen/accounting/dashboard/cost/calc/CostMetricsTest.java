package com.leadsgen.accounting.dashboard.cost.calc;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.dashboard.DashboardPeriodResolver.Bucket;
import com.leadsgen.accounting.dashboard.cost.dto.CostAnalyticsResponse.ComponentDiff;
import com.leadsgen.accounting.dashboard.cost.dto.CostAnalyticsResponse.Kpi;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class CostMetricsTest {

  static final LocalDate D1 = LocalDate.of(2026, 8, 3);
  static final LocalDate D2 = LocalDate.of(2026, 8, 10);

  /** Kiện: tự tính, xưởng tính, diff = tự tính − xưởng (diff tổng = diff ship cho gọn). */
  static CostPackage pkg(
      String id,
      String order,
      String ws,
      String inv,
      LocalDate d,
      String status,
      String self,
      String workshop) {
    BigDecimal s = self == null ? null : new BigDecimal(self);
    BigDecimal w = workshop == null ? null : new BigDecimal(workshop);
    BigDecimal diff = s == null || w == null ? null : s.subtract(w);
    return new CostPackage(
        id, order, "S1", ws, inv, d, status, s, w, BigDecimal.ZERO, diff, null, null, diff, null);
  }

  final List<CostPackage> packages =
      List.of(
          pkg("P1", "O1", "Denali", "INV-1", D1, "MATCHED", "10.00", "10.00"),
          pkg(
              "P2",
              "O2",
              "Denali",
              "INV-1",
              D1,
              "MISMATCH",
              "10.00",
              "12.50"), // xưởng tính thừa 2.50
          pkg(
              "P3",
              "O3",
              "Rocky",
              "INV-2",
              D2,
              "MISMATCH",
              "8.00",
              "7.00"), // xưởng tính thiếu 1.00
          pkg("P4", "O4", "Rocky", null, D2, "NO_INFO", "9.00", null),
          pkg("P5", "O5", null, null, D2, "MISSING_PRICE", null, "5.00"));

  @Test
  void kpi_congTheoKien_vaTachThuaThieu() {
    Kpi k = CostMetrics.kpi(packages, List.of());

    assertThat(k.packages()).isEqualTo(5);
    assertThat(k.matched()).isEqualTo(1);
    assertThat(k.mismatch()).isEqualTo(2);
    assertThat(k.noInfo()).isEqualTo(1);
    assertThat(k.missingPrice()).isEqualTo(1);
    assertThat(k.matchRatePct()).isEqualByComparingTo("20.00");
    assertThat(k.workshopTotal()).isEqualByComparingTo("34.50");
    assertThat(k.selfTotal()).isEqualByComparingTo("37.00");
    assertThat(k.overcharged()).isEqualByComparingTo("2.50");
    assertThat(k.undercharged()).isEqualByComparingTo("1.00");
    assertThat(k.netDiff()).isEqualByComparingTo("-1.50");
    assertThat(k.workshopTotalChangePct()).isNull(); // kỳ trước trống → không so được
    assertThat(k.matchRateChangePts()).isNull();
  }

  @Test
  void kpi_soVoiKyTruoc() {
    Kpi k =
        CostMetrics.kpi(
            packages, List.of(pkg("X", "OX", "Denali", null, D1, "MATCHED", "20.00", "23.00")));

    assertThat(k.workshopTotalChangePct()).isEqualByComparingTo("50.00"); // 34.50 so với 23.00
    assertThat(k.overchargedChangePct()).isEqualByComparingTo("-16.67"); // 2.50 so với 3.00
    assertThat(k.matchRateChangePts()).isEqualByComparingTo("-80.00");
  }

  @Test
  void trend_chiaTheoMoc() {
    var buckets =
        List.of(new Bucket("T1", D1, D1.plusDays(6)), new Bucket("T2", D2, D2.plusDays(6)));

    var t = CostMetrics.trend(packages, buckets);

    assertThat(t.get(0).workshopTotal()).isEqualByComparingTo("22.50");
    assertThat(t.get(0).overcharged()).isEqualByComparingTo("2.50");
    assertThat(t.get(1).undercharged()).isEqualByComparingTo("1.00");
  }

  @Test
  void components_choBietSaiOKhoanNao() {
    List<ComponentDiff> c = CostMetrics.components(packages);

    ComponentDiff ship =
        c.stream().filter(x -> x.component().equals("SHIP")).findFirst().orElseThrow();
    assertThat(ship.packages()).isEqualTo(2);
    assertThat(ship.overcharged()).isEqualByComparingTo("2.50");
    assertThat(
            c.stream()
                .filter(x -> x.component().equals("BASE"))
                .findFirst()
                .orElseThrow()
                .packages())
        .isZero();
  }

  @Test
  void xepHangXuong_theoTienTinhThua() {
    var rows = CostMetrics.workshops(packages, 10);

    assertThat(rows.get(0).workshop()).isEqualTo("Denali");
    assertThat(rows.get(0).mismatchRatePct()).isEqualByComparingTo("50.00");
    assertThat(rows).extracting(r -> r.workshop()).contains(CostPackage.UNKNOWN_WORKSHOP);
  }

  @Test
  void hoaDon_chiLayHoaDonCoKienLech() {
    var rows = CostMetrics.invoices(packages, 10);

    assertThat(rows).extracting(r -> r.invoiceNo()).containsExactly("INV-1", "INV-2");
    assertThat(rows.get(0).overcharged()).isEqualByComparingTo("2.50");
    assertThat(rows.get(0).packages()).isEqualTo(2);
  }
}
