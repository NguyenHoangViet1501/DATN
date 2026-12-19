package com.leadsgen.accounting.dashboard.cost.calc;

import com.leadsgen.accounting.dashboard.DashboardPeriodResolver.Bucket;
import com.leadsgen.accounting.dashboard.cost.dto.CostAnalyticsResponse.Profit;
import com.leadsgen.accounting.dashboard.cost.dto.CostAnalyticsResponse.ProfitPoint;
import com.leadsgen.accounting.dashboard.cost.dto.CostAnalyticsResponse.ProfitRow;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * Lợi nhuận gộp = doanh thu − giá vốn, tính trên các đơn CÓ CẢ HAI (thuần — không truy cập DB).
 *
 * <ul>
 *   <li><b>Theo bảng giá:</b> buyer paid tự tính − Σ giá vốn tự tính các kiện. Chỉ đơn mà doanh thu
 *       và MỌI kiện đều đã có giá (thiếu 1 kiện thì giá vốn bị hụt, biên lợi nhuận sẽ ảo).
 *   <li><b>Thực tế:</b> buyer paid thực tế − Σ số xưởng tính các kiện. Chỉ đơn đã có thực thu và
 *       hoá đơn xưởng của MỌI kiện.
 * </ul>
 *
 * <p>Đơn có kiện ở nhiều xưởng được tính cho xưởng của kiện đầu tiên (theo mã kiện) — hiếm gặp.
 */
public final class ProfitMetrics {

  /** Seller có ít hơn số đơn này không đưa vào danh sách "biên thấp nhất" (tránh nhiễu). */
  static final int MIN_ORDERS_FOR_LOW_MARGIN = 10;

  private ProfitMetrics() {}

  /** 1 đơn đã ghép doanh thu + giá vốn. */
  record OrderProfit(
      String orderId,
      String sellerId,
      String workshop,
      LocalDate paymentDate,
      BigDecimal revenueSelf,
      BigDecimal costSelf,
      BigDecimal revenueActual,
      BigDecimal costActual) {

    boolean hasActual() {
      return revenueActual != null && costActual != null;
    }
  }

  /** Bộ cộng dồn theo bảng giá cho 1 nhóm đơn. */
  static final class Acc {
    long orders;
    BigDecimal revenue = BigDecimal.ZERO;
    BigDecimal cost = BigDecimal.ZERO;

    void add(OrderProfit o) {
      orders++;
      revenue = revenue.add(o.revenueSelf());
      cost = cost.add(o.costSelf());
    }

    ProfitRow row(String key) {
      BigDecimal profit = revenue.subtract(cost);
      return new ProfitRow(
          key,
          orders,
          Money.of(revenue),
          Money.of(cost),
          Money.of(profit),
          Money.pct(profit, revenue));
    }
  }

  /** Ghép doanh thu với giá vốn theo mã đơn; bỏ đơn thiếu một trong hai hoặc thiếu giá. */
  static List<OrderProfit> match(List<RevenueOrder> revenues, List<CostPackage> packages) {
    Map<String, List<CostPackage>> byOrder = new TreeMap<>();
    for (CostPackage p : packages) {
      if (p.orderId() != null) {
        byOrder.computeIfAbsent(p.orderId(), k -> new ArrayList<>()).add(p);
      }
    }
    List<OrderProfit> out = new ArrayList<>();
    for (RevenueOrder r : revenues) {
      List<CostPackage> pkgs = byOrder.get(r.orderId());
      if (r.revenueSelf() == null
          || pkgs == null
          || pkgs.stream().anyMatch(p -> p.selfTotal() == null)) {
        continue;
      }
      pkgs.sort(Comparator.comparing(CostPackage::packageId));
      BigDecimal costSelf =
          pkgs.stream().map(CostPackage::selfTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
      boolean allBilled = pkgs.stream().allMatch(p -> p.workshopTotal() != null);
      BigDecimal costActual =
          allBilled
              ? pkgs.stream()
                  .map(CostPackage::workshopTotal)
                  .reduce(BigDecimal.ZERO, BigDecimal::add)
              : null;
      out.add(
          new OrderProfit(
              r.orderId(),
              r.sellerId(),
              pkgs.get(0).workshopOrUnknown(),
              r.paymentDate(),
              r.revenueSelf(),
              costSelf,
              r.revenueActual(),
              costActual));
    }
    return out;
  }

  public static Profit profit(
      List<RevenueOrder> revenues, List<CostPackage> packages, List<Bucket> buckets, int limit) {
    List<OrderProfit> orders = match(revenues, packages);
    Acc self = new Acc();
    orders.forEach(self::add);
    BigDecimal revenueActual = BigDecimal.ZERO;
    BigDecimal costActual = BigDecimal.ZERO;
    long actualOrders = 0;
    for (OrderProfit o : orders) {
      if (o.hasActual()) {
        actualOrders++;
        revenueActual = revenueActual.add(o.revenueActual());
        costActual = costActual.add(o.costActual());
      }
    }
    BigDecimal profitSelf = self.revenue.subtract(self.cost);
    BigDecimal profitActual = revenueActual.subtract(costActual);
    return new Profit(
        orders.size(),
        revenues.size(),
        Money.of(self.revenue),
        Money.of(self.cost),
        Money.of(profitSelf),
        Money.pct(profitSelf, self.revenue),
        actualOrders,
        Money.of(revenueActual),
        Money.of(costActual),
        Money.of(profitActual),
        Money.pct(profitActual, revenueActual),
        trend(orders, buckets),
        topBy(orders, OrderProfit::sellerId, limit),
        lowMargin(orders, limit),
        topBy(orders, OrderProfit::workshop, limit));
  }

  static List<ProfitPoint> trend(List<OrderProfit> orders, List<Bucket> buckets) {
    List<ProfitPoint> out = new ArrayList<>();
    for (Bucket b : buckets) {
      Acc acc = new Acc();
      orders.stream()
          .filter(o -> o.paymentDate() != null && b.contains(o.paymentDate()))
          .forEach(acc::add);
      ProfitRow row = acc.row(b.label());
      out.add(new ProfitPoint(b.label(), row.revenue(), row.cost(), row.profit()));
    }
    return out;
  }

  /** Nhóm theo khoá, xếp theo lợi nhuận giảm dần. */
  static List<ProfitRow> topBy(
      List<OrderProfit> orders, Function<OrderProfit, String> key, int limit) {
    return group(orders, key).stream()
        .sorted(Comparator.comparing(ProfitRow::profit).reversed().thenComparing(ProfitRow::key))
        .limit(limit)
        .toList();
  }

  /** Seller có biên lợi nhuận thấp nhất (đủ số đơn để có ý nghĩa). */
  static List<ProfitRow> lowMargin(List<OrderProfit> orders, int limit) {
    return group(orders, OrderProfit::sellerId).stream()
        .filter(r -> r.orders() >= MIN_ORDERS_FOR_LOW_MARGIN)
        .sorted(Comparator.comparing(ProfitRow::marginPct).thenComparing(ProfitRow::key))
        .limit(limit)
        .toList();
  }

  private static List<ProfitRow> group(
      List<OrderProfit> orders, Function<OrderProfit, String> key) {
    Map<String, Acc> groups = new LinkedHashMap<>();
    for (OrderProfit o : orders) {
      String k = key.apply(o);
      groups.computeIfAbsent(k == null || k.isBlank() ? "(Không rõ)" : k, x -> new Acc()).add(o);
    }
    return groups.entrySet().stream().map(e -> e.getValue().row(e.getKey())).toList();
  }
}
