package com.leadsgen.accounting.dashboard.cost;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.dashboard.cost.dto.CostAnalyticsQuery;
import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CostAnalyticsServiceImplTest {

  @Mock private CostAnalyticsRepository repository;
  @InjectMocks private CostAnalyticsServiceImpl service;

  /** Hàng giống native query: ngày kiểu java.sql.Date, tiền kiểu BigDecimal. */
  static Object[] row(
      String pkg,
      String order,
      String seller,
      String ws,
      LocalDate d,
      String self,
      String workshop) {
    BigDecimal diff = new BigDecimal(self).subtract(new BigDecimal(workshop));
    return new Object[] {
      pkg,
      order,
      seller,
      ws,
      "INV",
      Date.valueOf(d),
      diff.signum() == 0 ? "MATCHED" : "MISMATCH",
      new BigDecimal(self),
      new BigDecimal(workshop),
      null,
      diff,
      null,
      null,
      diff,
      null
    };
  }

  @Test
  void tachKyHienTaiVaKyTruoc_locTheoXuong_vaGiuDanhSachLuaChon() {
    // Kỳ tuỳ chọn 10/08–16/08 → kỳ trước 03/08–09/08.
    when(repository.findPackages(any(), any()))
        .thenReturn(
            List.of(
                row("P1", "O1", "S1", "Denali", LocalDate.of(2026, 8, 11), "10.00", "12.00"),
                row("P2", "O2", "S2", "Rocky", LocalDate.of(2026, 8, 12), "5.00", "5.00"),
                row("P0", "O0", "S1", "Denali", LocalDate.of(2026, 8, 4), "10.00", "11.00")));
    when(repository.findCompletedRevenueOrders(any(), any()))
        .thenReturn(
            List.<Object[]>of(
                new Object[] {
                  "O1", "S1", Date.valueOf(LocalDate.of(2026, 8, 11)), new BigDecimal("20.00"), null
                }));

    var res =
        service.analytics(
            new CostAnalyticsQuery(
                "custom", LocalDate.of(2026, 8, 10), LocalDate.of(2026, 8, 16), null, "Denali"));

    assertThat(res.kpi().packages()).isEqualTo(1); // chỉ P1 (Denali, trong kỳ)
    assertThat(res.kpi().overcharged()).isEqualByComparingTo("2.00");
    assertThat(res.kpi().overchargedChangePct())
        .isEqualByComparingTo("100.00"); // 2.00 so với 1.00 kỳ trước
    assertThat(res.options().workshops())
        .containsExactly("Denali", "Rocky"); // không bị thu hẹp theo lọc
    assertThat(res.profit().orders()).isEqualTo(1);
    assertThat(res.profit().profitSelf()).isEqualByComparingTo("10.00");
    // Nạp 1 lần từ đầu kỳ trước tới hết kỳ hiện tại; mặc định mọi kỳ chưa xoá.
    verify(repository)
        .findPackages(
            eq(LocalDateTime.of(2026, 8, 3, 0, 0)), eq(LocalDateTime.of(2026, 8, 17, 0, 0)));
  }
}
