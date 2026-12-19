package com.leadsgen.accounting.dashboard.cost.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Toàn bộ số liệu dashboard giá vốn + lợi nhuận gộp trong 1 response.
 *
 * <p>Quy ước chênh lệch: {@code overcharged} = xưởng tính THỪA so với bảng giá (mình trả thừa —
 * tiền có thể đòi lại); {@code undercharged} = xưởng tính THIẾU. Cả hai là số dương.
 */
public record CostAnalyticsResponse(
    String period,
    LocalDate startDate,
    LocalDate endDate,
    Kpi kpi,
    List<TrendPoint> trend,
    List<ComponentDiff> components,
    List<WorkshopRow> workshops,
    List<InvoiceRow> invoices,
    Profit profit,
    Options options) {

  /**
   * @param matchRatePct kiện khớp / tổng kiện × 100
   * @param workshopTotalChangePct, overchargedChangePct so với kỳ liền trước cùng độ dài; null khi
   *     kỳ trước = 0
   * @param matchRateChangePts chênh lệch tỷ lệ khớp (điểm %) so với kỳ trước
   */
  public record Kpi(
      long packages,
      long matched,
      long mismatch,
      long noInfo,
      long missingPrice,
      BigDecimal matchRatePct,
      BigDecimal workshopTotal,
      BigDecimal selfTotal,
      BigDecimal overcharged,
      BigDecimal undercharged,
      BigDecimal netDiff,
      BigDecimal refundTotal,
      BigDecimal workshopTotalChangePct,
      BigDecimal overchargedChangePct,
      BigDecimal matchRateChangePts) {}

  public record TrendPoint(
      String label,
      BigDecimal workshopTotal,
      BigDecimal selfTotal,
      BigDecimal overcharged,
      BigDecimal undercharged) {}

  /** Chênh lệch theo khoản: BASE | SHIP | LABEL | TAX. */
  public record ComponentDiff(
      String component, long packages, BigDecimal overcharged, BigDecimal undercharged) {}

  public record WorkshopRow(
      String workshop,
      long packages,
      long mismatch,
      BigDecimal mismatchRatePct,
      BigDecimal workshopTotal,
      BigDecimal overcharged,
      BigDecimal undercharged) {}

  public record InvoiceRow(
      String invoiceNo,
      String workshop,
      long packages,
      long mismatch,
      BigDecimal overcharged,
      BigDecimal netDiff) {}

  /**
   * Lợi nhuận gộp trên các đơn CÓ CẢ doanh thu (kỳ doanh thu đã hoàn thành) và giá vốn (mọi kiện đã
   * có giá).
   *
   * @param revenueOrders số đơn có doanh thu trong kỳ — so với {@code orders} để biết độ phủ
   * @param actualOrders số đơn tính được lợi nhuận THỰC TẾ (đã có thực thu + hoá đơn xưởng mọi
   *     kiện)
   */
  public record Profit(
      long orders,
      long revenueOrders,
      BigDecimal revenueSelf,
      BigDecimal costSelf,
      BigDecimal profitSelf,
      BigDecimal marginSelfPct,
      long actualOrders,
      BigDecimal revenueActual,
      BigDecimal costActual,
      BigDecimal profitActual,
      BigDecimal marginActualPct,
      List<ProfitPoint> trend,
      List<ProfitRow> sellers,
      List<ProfitRow> lowMarginSellers,
      List<ProfitRow> workshops) {}

  public record ProfitPoint(String label, BigDecimal revenue, BigDecimal cost, BigDecimal profit) {}

  public record ProfitRow(
      String key,
      long orders,
      BigDecimal revenue,
      BigDecimal cost,
      BigDecimal profit,
      BigDecimal marginPct) {}

  /** Giá trị cho 2 dropdown lọc, theo đúng kỳ đang xem (không phụ thuộc lựa chọn hiện tại). */
  public record Options(List<String> workshops, List<String> sellers) {}
}
