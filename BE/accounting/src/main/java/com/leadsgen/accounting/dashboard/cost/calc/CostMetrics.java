package com.leadsgen.accounting.dashboard.cost.calc;

import com.leadsgen.accounting.dashboard.DashboardPeriodResolver.Bucket;
import com.leadsgen.accounting.dashboard.cost.dto.CostAnalyticsResponse.ComponentDiff;
import com.leadsgen.accounting.dashboard.cost.dto.CostAnalyticsResponse.InvoiceRow;
import com.leadsgen.accounting.dashboard.cost.dto.CostAnalyticsResponse.Kpi;
import com.leadsgen.accounting.dashboard.cost.dto.CostAnalyticsResponse.TrendPoint;
import com.leadsgen.accounting.dashboard.cost.dto.CostAnalyticsResponse.WorkshopRow;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Chỉ số dashboard giá vốn tính từ danh sách kiện đã gộp (thuần — không truy cập DB, test bằng
 * {@code new}). Mọi số cộng THEO KIỆN, mỗi kiện 1 lần.
 */
public final class CostMetrics {

  private CostMetrics() {}

  /** Bộ cộng dồn cho 1 nhóm kiện. */
  static final class Acc {
    long packages;
    long matched;
    long mismatch;
    long noInfo;
    long missingPrice;
    BigDecimal workshopTotal = BigDecimal.ZERO;
    BigDecimal selfTotal = BigDecimal.ZERO;
    BigDecimal over = BigDecimal.ZERO;
    BigDecimal under = BigDecimal.ZERO;
    BigDecimal net = BigDecimal.ZERO;
    BigDecimal refund = BigDecimal.ZERO;

    Acc add(CostPackage p) {
      packages++;
      switch (p.status() == null ? "" : p.status()) {
        case CostPackage.MATCHED -> matched++;
        case CostPackage.MISMATCH -> mismatch++;
        case CostPackage.NO_INFO -> noInfo++;
        case CostPackage.MISSING_PRICE -> missingPrice++;
        default -> {
          // trạng thái lạ: chỉ tính vào tổng kiện
        }
      }
      workshopTotal = workshopTotal.add(Money.nz(p.workshopTotal()));
      selfTotal = selfTotal.add(Money.nz(p.selfTotal()));
      over = over.add(Money.over(p.totalDiff()));
      under = under.add(Money.under(p.totalDiff()));
      net = net.add(Money.nz(p.totalDiff()));
      refund = refund.add(Money.nz(p.refund()));
      return this;
    }

    BigDecimal matchRate() {
      return Money.pct(matched, packages);
    }
  }

  static Acc sum(List<CostPackage> packages) {
    Acc acc = new Acc();
    packages.forEach(acc::add);
    return acc;
  }

  public static Kpi kpi(List<CostPackage> current, List<CostPackage> previous) {
    Acc c = sum(current);
    Acc p = sum(previous);
    BigDecimal rateChange = previous.isEmpty() ? null : c.matchRate().subtract(p.matchRate());
    return new Kpi(
        c.packages,
        c.matched,
        c.mismatch,
        c.noInfo,
        c.missingPrice,
        c.matchRate(),
        Money.of(c.workshopTotal),
        Money.of(c.selfTotal),
        Money.of(c.over),
        Money.of(c.under),
        Money.of(c.net),
        Money.of(c.refund),
        Money.change(c.workshopTotal, p.workshopTotal),
        Money.change(c.over, p.over),
        rateChange);
  }

  public static List<TrendPoint> trend(List<CostPackage> packages, List<Bucket> buckets) {
    List<TrendPoint> out = new ArrayList<>();
    for (Bucket b : buckets) {
      Acc acc = new Acc();
      packages.stream()
          .filter(p -> p.paymentDate() != null && b.contains(p.paymentDate()))
          .forEach(acc::add);
      out.add(
          new TrendPoint(
              b.label(),
              Money.of(acc.workshopTotal),
              Money.of(acc.selfTotal),
              Money.of(acc.over),
              Money.of(acc.under)));
    }
    return out;
  }

  /** Chênh lệch theo khoản — cho biết xưởng hay tính sai ở đâu. */
  public static List<ComponentDiff> components(List<CostPackage> packages) {
    Map<String, Function<CostPackage, BigDecimal>> parts = new LinkedHashMap<>();
    parts.put("BASE", CostPackage::baseDiff);
    parts.put("SHIP", CostPackage::shipDiff);
    parts.put("LABEL", CostPackage::labelDiff);
    parts.put("TAX", CostPackage::taxDiff);
    List<ComponentDiff> out = new ArrayList<>();
    parts.forEach(
        (name, getter) -> {
          long count = 0;
          BigDecimal over = BigDecimal.ZERO;
          BigDecimal under = BigDecimal.ZERO;
          for (CostPackage p : packages) {
            BigDecimal d = getter.apply(p);
            if (d != null && d.signum() != 0) {
              count++;
              over = over.add(Money.over(d));
              under = under.add(Money.under(d));
            }
          }
          out.add(new ComponentDiff(name, count, Money.of(over), Money.of(under)));
        });
    return out;
  }

  /** Xưởng xếp theo số tiền tính thừa giảm dần, rồi tỷ lệ kiện lệch. */
  public static List<WorkshopRow> workshops(List<CostPackage> packages, int limit) {
    Map<String, Acc> byWorkshop = new LinkedHashMap<>();
    packages.forEach(p -> byWorkshop.computeIfAbsent(p.workshopOrUnknown(), k -> new Acc()).add(p));
    return byWorkshop.entrySet().stream()
        .map(
            e ->
                new WorkshopRow(
                    e.getKey(),
                    e.getValue().packages,
                    e.getValue().mismatch,
                    Money.pct(e.getValue().mismatch, e.getValue().packages),
                    Money.of(e.getValue().workshopTotal),
                    Money.of(e.getValue().over),
                    Money.of(e.getValue().under)))
        .sorted(
            Comparator.comparing(WorkshopRow::overcharged)
                .thenComparing(WorkshopRow::mismatchRatePct)
                .reversed()
                .thenComparing(WorkshopRow::workshop))
        .limit(limit)
        .toList();
  }

  /** Hoá đơn có kiện lệch, xếp theo số tiền tính thừa giảm dần — danh sách để khiếu nại xưởng. */
  public static List<InvoiceRow> invoices(List<CostPackage> packages, int limit) {
    Map<String, Acc> byInvoice = new LinkedHashMap<>();
    Map<String, String> workshopOf = new LinkedHashMap<>();
    for (CostPackage p : packages) {
      if (p.invoiceNo() == null || p.invoiceNo().isBlank()) {
        continue;
      }
      byInvoice.computeIfAbsent(p.invoiceNo(), k -> new Acc()).add(p);
      workshopOf.putIfAbsent(p.invoiceNo(), p.workshopOrUnknown());
    }
    return byInvoice.entrySet().stream()
        .filter(e -> e.getValue().mismatch > 0)
        .map(
            e ->
                new InvoiceRow(
                    e.getKey(),
                    workshopOf.get(e.getKey()),
                    e.getValue().packages,
                    e.getValue().mismatch,
                    Money.of(e.getValue().over),
                    Money.of(e.getValue().net)))
        .sorted(
            Comparator.comparing(InvoiceRow::overcharged)
                .thenComparing(r -> r.netDiff().abs())
                .reversed()
                .thenComparing(InvoiceRow::invoiceNo))
        .limit(limit)
        .toList();
  }
}
