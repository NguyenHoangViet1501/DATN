package com.leadsgen.accounting.dashboard.cost;

import com.leadsgen.accounting.dashboard.DashboardPeriodResolver;
import com.leadsgen.accounting.dashboard.DashboardPeriodResolver.Bucket;
import com.leadsgen.accounting.dashboard.DashboardPeriodResolver.Period;
import com.leadsgen.accounting.dashboard.cost.calc.CostMetrics;
import com.leadsgen.accounting.dashboard.cost.calc.CostPackage;
import com.leadsgen.accounting.dashboard.cost.calc.ProfitMetrics;
import com.leadsgen.accounting.dashboard.cost.calc.RevenueOrder;
import com.leadsgen.accounting.dashboard.cost.dto.CostAnalyticsQuery;
import com.leadsgen.accounting.dashboard.cost.dto.CostAnalyticsResponse;
import com.leadsgen.accounting.dashboard.cost.dto.CostAnalyticsResponse.Options;
import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Điều phối: nạp kiện (kỳ trước + kỳ hiện tại trong 1 truy vấn) và doanh thu theo đơn, ép kiểu, lọc
 * theo seller / xưởng, rồi giao cho {@link CostMetrics} / {@link ProfitMetrics} tính.
 */
@Service
@RequiredArgsConstructor
public class CostAnalyticsServiceImpl implements CostAnalyticsService {

  /** Số dòng của mỗi bảng xếp hạng. */
  static final int TOP_LIMIT = 10;

  private final CostAnalyticsRepository repository;

  @Override
  @Transactional(readOnly = true)
  public CostAnalyticsResponse analytics(CostAnalyticsQuery query) {
    Period period =
        DashboardPeriodResolver.resolve(query.period(), query.from(), query.to(), LocalDate.now());
    Period previous = period.previous();
    LocalDateTime end = period.endDate().plusDays(1).atStartOfDay();

    List<CostPackage> loaded =
        repository.findPackages(previous.startDate().atStartOfDay(), end).stream()
            .map(CostAnalyticsServiceImpl::toPackage)
            .toList();
    List<CostPackage> inPeriod = within(loaded, period);
    Options options = options(inPeriod);
    String seller = blankToNull(query.sellerId());
    String workshop = blankToNull(query.workshop());
    List<CostPackage> current = filter(inPeriod, seller, workshop);
    List<CostPackage> before = filter(within(loaded, previous), seller, workshop);

    List<RevenueOrder> revenues =
        repository.findCompletedRevenueOrders(period.startDate().atStartOfDay(), end).stream()
            .map(CostAnalyticsServiceImpl::toRevenue)
            .filter(r -> seller == null || seller.equals(r.sellerId()))
            .toList();
    List<Bucket> buckets = DashboardPeriodResolver.buckets(period);

    return new CostAnalyticsResponse(
        period.name(),
        period.startDate(),
        period.endDate(),
        CostMetrics.kpi(current, before),
        CostMetrics.trend(current, buckets),
        CostMetrics.components(current),
        CostMetrics.workshops(current, TOP_LIMIT),
        CostMetrics.invoices(current, TOP_LIMIT),
        ProfitMetrics.profit(revenues, current, buckets, TOP_LIMIT),
        options);
  }

  private static List<CostPackage> within(List<CostPackage> packages, Period period) {
    return packages.stream()
        .filter(
            p ->
                p.paymentDate() != null
                    && !p.paymentDate().isBefore(period.startDate())
                    && !p.paymentDate().isAfter(period.endDate()))
        .toList();
  }

  private static List<CostPackage> filter(
      List<CostPackage> packages, String seller, String workshop) {
    return packages.stream()
        .filter(p -> seller == null || seller.equals(p.sellerId()))
        .filter(p -> workshop == null || workshop.equals(p.workshopOrUnknown()))
        .toList();
  }

  private static Options options(List<CostPackage> packages) {
    List<String> workshops =
        packages.stream().map(CostPackage::workshopOrUnknown).distinct().sorted().toList();
    List<String> sellers =
        packages.stream()
            .map(CostPackage::sellerId)
            .filter(Objects::nonNull)
            .distinct()
            .sorted()
            .toList();
    return new Options(workshops, sellers);
  }

  // ---- ép kiểu hàng native query (thứ tự cột: xem CostAnalyticsRepository) ----

  static CostPackage toPackage(Object[] r) {
    return new CostPackage(
        text(r[0]),
        text(r[1]),
        text(r[2]),
        text(r[3]),
        text(r[4]),
        date(r[5]),
        text(r[6]),
        money(r[7]),
        money(r[8]),
        money(r[9]),
        money(r[10]),
        money(r[11]),
        money(r[12]),
        money(r[13]),
        money(r[14]));
  }

  static RevenueOrder toRevenue(Object[] r) {
    return new RevenueOrder(text(r[0]), text(r[1]), date(r[2]), money(r[3]), money(r[4]));
  }

  private static String text(Object v) {
    return v == null ? null : v.toString();
  }

  private static BigDecimal money(Object v) {
    if (v == null) {
      return null;
    }
    return v instanceof BigDecimal d ? d : new BigDecimal(v.toString());
  }

  private static LocalDate date(Object v) {
    if (v instanceof LocalDate d) {
      return d;
    }
    if (v instanceof Date d) {
      return d.toLocalDate();
    }
    return v == null ? null : LocalDate.parse(v.toString().substring(0, 10));
  }

  private static String blankToNull(String v) {
    return v == null || v.isBlank() ? null : v.trim();
  }
}
