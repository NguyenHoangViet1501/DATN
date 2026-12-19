package com.leadsgen.accounting.dashboard.cost.calc;

import static com.leadsgen.accounting.dashboard.cost.calc.CostMetricsTest.D1;
import static com.leadsgen.accounting.dashboard.cost.calc.CostMetricsTest.pkg;
import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.dashboard.DashboardPeriodResolver.Bucket;
import com.leadsgen.accounting.dashboard.cost.dto.CostAnalyticsResponse.Profit;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProfitMetricsTest {

  static RevenueOrder rev(String order, String seller, String self, String actual) {
    return new RevenueOrder(
        order,
        seller,
        D1,
        self == null ? null : new BigDecimal(self),
        actual == null ? null : new BigDecimal(actual));
  }

  final List<Bucket> buckets = List.of(new Bucket("T1", D1, D1.plusDays(6)));

  @Test
  void loiNhuanGop_theoBangGiaVaThucTe_congMoiKienCuaDon() {
    var packages =
        List.of(
            pkg("P1", "O1", "Denali", "I", D1, "MATCHED", "6.00", "6.00"),
            pkg("P2", "O1", "Denali", "I", D1, "MATCHED", "4.00", "5.00"), // đơn O1 có 2 kiện
            pkg("P3", "O2", "Rocky", "I", D1, "MATCHED", "8.00", "8.00"));
    var revenues = List.of(rev("O1", "S1", "25.00", "24.00"), rev("O2", "S2", "10.00", null));

    Profit p = ProfitMetrics.profit(revenues, packages, buckets, 10);

    assertThat(p.orders()).isEqualTo(2);
    assertThat(p.revenueSelf()).isEqualByComparingTo("35.00");
    assertThat(p.costSelf()).isEqualByComparingTo("18.00");
    assertThat(p.profitSelf()).isEqualByComparingTo("17.00");
    assertThat(p.marginSelfPct()).isEqualByComparingTo("48.57");
    // Thực tế chỉ có O1 (O2 chưa có thực thu): 24 − (6 + 5) = 13.
    assertThat(p.actualOrders()).isEqualTo(1);
    assertThat(p.profitActual()).isEqualByComparingTo("13.00");
    assertThat(p.trend().get(0).profit()).isEqualByComparingTo("17.00");
    assertThat(p.sellers().get(0).key()).isEqualTo("S1");
  }

  @Test
  void boDonThieuGiaHoacThieuMotBen() {
    var packages =
        List.of(
            pkg(
                "P1",
                "O1",
                "Denali",
                "I",
                D1,
                "MISSING_PRICE",
                null,
                "6.00"), // kiện thiếu giá → bỏ đơn
            pkg(
                "P2", "O3", "Denali", "I", D1, "MATCHED", "5.00",
                "5.00")); // không có doanh thu → bỏ
    var revenues = List.of(rev("O1", "S1", "20.00", "20.00"), rev("O2", "S1", "9.00", "9.00"));

    Profit p = ProfitMetrics.profit(revenues, packages, buckets, 10);

    assertThat(p.orders()).isZero();
    assertThat(p.revenueOrders()).isEqualTo(2);
    assertThat(p.marginSelfPct()).isEqualByComparingTo("0.00");
  }

  @Test
  void sellerBienThapNhat_chiTinhSellerDuSoDon() {
    List<CostPackage> packages = new ArrayList<>();
    List<RevenueOrder> revenues = new ArrayList<>();
    for (int i = 0; i < 12; i++) {
      packages.add(pkg("A" + i, "OA" + i, "Denali", "I", D1, "MATCHED", "9.00", "9.00"));
      revenues.add(rev("OA" + i, "LOW", "10.00", "10.00")); // biên 10%
      packages.add(pkg("B" + i, "OB" + i, "Denali", "I", D1, "MATCHED", "5.00", "5.00"));
      revenues.add(rev("OB" + i, "HIGH", "10.00", "10.00")); // biên 50%
    }
    packages.add(pkg("C", "OC", "Denali", "I", D1, "MATCHED", "9.90", "9.90"));
    revenues.add(rev("OC", "FEW", "10.00", "10.00")); // biên 1% nhưng chỉ 1 đơn

    Profit p = ProfitMetrics.profit(revenues, packages, buckets, 10);

    assertThat(p.lowMarginSellers()).extracting(r -> r.key()).containsExactly("LOW", "HIGH");
    assertThat(p.lowMarginSellers().get(0).marginPct()).isEqualByComparingTo("10.00");
  }
}
