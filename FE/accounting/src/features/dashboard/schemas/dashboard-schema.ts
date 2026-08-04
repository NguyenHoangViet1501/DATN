import { z } from "zod";

/**
 * BE trả JSON key snake_case (§1.8 — cấu hình Jackson toàn cục), FE dùng camelCase.
 * Mỗi schema vì thế parse snake_case rồi `.transform()` sang camelCase — giống các feature khác
 * (xem `features/revenue/schemas`). Component chỉ thấy type camelCase đã transform.
 */

/** Loại khoảng thời gian xem thống kê đối soát. */
export const periodTypeSchema = z.enum(["week", "month", "year", "custom"]);
export type PeriodType = z.infer<typeof periodTypeSchema>;

/** Số tiền / phần trăm: BE luôn trả số, thiếu field (non_null) → 0 để biểu đồ không vỡ. */
const amount = z.number().nullish();

function num(value: number | null | undefined): number {
  return value ?? 0;
}

/** Thống kê tổng quan KPI (Key Performance Indicators) đối soát doanh thu. */
export const kpiSummarySchema = z
  .object({
    buyer_paid_actual_total: amount, // Buyer Paid thực tế thu từ Sale Report (payment history)
    buyer_paid_self_total: amount, // Buyer Paid tự tính theo hệ thống (tier hiện tại)
    revenue_growth_pct: amount, // % tăng trưởng Buyer Paid thực tế so với kỳ trước
    buyer_paid_cl_total: amount, // Chênh lệch CL = thực tế - tự tính
    buyer_paid_cms_total: amount, // Buyer Paid CMS = seller_paid_system + scan_self
    diff_self_cms_total: amount, // Chênh lệch tự tính - CMS
    tier_diff_t6_t0_total: amount, // Tổng chênh lệch Tier T6 vs T0
    factory_revenue_net_total: amount, // Doanh thu xưởng ròng sau refund
    factory_refund_total: amount, // Tiền refund xưởng
    total_orders: amount,
    matched_orders: amount, // Số đơn MATCHED (khớp 100%)
    mismatched_orders: amount, // Số đơn MISMATCH (lệch tiền)
    missing_price_orders: amount, // Số đơn MISSING_PRICE (thiếu bảng giá)
    no_payment_orders: amount, // Số đơn NO_PAYMENT (chưa có thanh toán)
    match_rate_pct: amount, // Tỷ lệ khớp đối soát 100% (%)
    total_discrepancy_amount: amount, // Tổng tiền chênh lệch đơn MISMATCH
  })
  .transform((k) => ({
    buyerPaidActualTotal: num(k.buyer_paid_actual_total),
    buyerPaidSelfTotal: num(k.buyer_paid_self_total),
    revenueGrowthPct: num(k.revenue_growth_pct),
    buyerPaidClTotal: num(k.buyer_paid_cl_total),
    buyerPaidCmsTotal: num(k.buyer_paid_cms_total),
    diffSelfCmsTotal: num(k.diff_self_cms_total),
    tierDiffT6T0Total: num(k.tier_diff_t6_t0_total),
    factoryRevenueNetTotal: num(k.factory_revenue_net_total),
    factoryRefundTotal: num(k.factory_refund_total),
    totalOrders: num(k.total_orders),
    matchedOrders: num(k.matched_orders),
    mismatchedOrders: num(k.mismatched_orders),
    missingPriceOrders: num(k.missing_price_orders),
    noPaymentOrders: num(k.no_payment_orders),
    matchRatePct: num(k.match_rate_pct),
    totalDiscrepancyAmount: num(k.total_discrepancy_amount),
  }));
export type KpiSummary = z.infer<typeof kpiSummarySchema>;

/** 1 điểm thời gian trên biểu đồ xu hướng (tuần = 7 ngày, tháng = 4 tuần, năm = 12 tháng). */
export const timeSeriesPointSchema = z
  .object({
    label: z.string(), // "T2".."CN" | "Tuần 1".."Tuần 4" | "T1/2026".."T12/2026"
    full_date: z.string(), // ngày đầu của mốc, "2026-07-20"
    buyer_paid_actual: amount,
    buyer_paid_self: amount,
    buyer_paid_cms: amount,
    factory_cost_net: amount, // Doanh thu xưởng sau refund trong mốc
    tier_diff_t6_t0: amount,
    order_count: amount,
  })
  .transform((p) => ({
    label: p.label,
    fullDate: p.full_date,
    buyerPaidActual: num(p.buyer_paid_actual),
    buyerPaidSelf: num(p.buyer_paid_self),
    buyerPaidCms: num(p.buyer_paid_cms),
    factoryCostNet: num(p.factory_cost_net),
    tierDiffT6T0: num(p.tier_diff_t6_t0),
    orderCount: num(p.order_count),
  }));
export type TimeSeriesPoint = z.infer<typeof timeSeriesPointSchema>;

/** Thống kê 1 Seller trong bảng xếp hạng. */
export const sellerAnalyticsSchema = z
  .object({
    seller_id: z.string(),
    seller_email: z.string().nullish(), // BE bỏ field khi seller chưa có trong bảng tier
    buyer_paid_self: amount,
    buyer_paid_actual: amount,
    buyer_paid_cms: amount,
    tier_diff_t6_t0: amount,
    total_orders: amount,
    matched_count: amount,
    mismatch_count: amount,
    revenue_share_pct: amount, // Tỷ trọng doanh thu tự tính (%)
  })
  .transform((s) => ({
    sellerId: s.seller_id,
    sellerEmail: s.seller_email ?? "",
    buyerPaidSelf: num(s.buyer_paid_self),
    buyerPaidActual: num(s.buyer_paid_actual),
    buyerPaidCms: num(s.buyer_paid_cms),
    tierDiffT6T0: num(s.tier_diff_t6_t0),
    totalOrders: num(s.total_orders),
    matchedCount: num(s.matched_count),
    mismatchCount: num(s.mismatch_count),
    revenueSharePct: num(s.revenue_share_pct),
  }));
export type SellerAnalytics = z.infer<typeof sellerAnalyticsSchema>;

/** Thống kê 1 Xưởng / Partner sản xuất (tên đã gộp theo tag ở BE). */
export const factoryAnalyticsSchema = z
  .object({
    partner_name: z.string(),
    total_quantity: amount, // Tổng số lượng gửi xưởng
    total_revenue: amount, // Chi phí sản xuất xưởng ban đầu
    refund_quantity: amount,
    amount_refund: amount,
    net_quantity: amount, // totalQuantity - refundQuantity
    net_revenue: amount, // totalRevenue - amountRefund
    refund_rate_pct: amount,
    cost_share_pct: amount, // Tỷ trọng chi phí xưởng (%)
  })
  .transform((f) => ({
    partnerName: f.partner_name,
    totalQuantity: num(f.total_quantity),
    totalRevenue: num(f.total_revenue),
    refundQuantity: num(f.refund_quantity),
    amountRefund: num(f.amount_refund),
    netQuantity: num(f.net_quantity),
    netRevenue: num(f.net_revenue),
    refundRatePct: num(f.refund_rate_pct),
    costSharePct: num(f.cost_share_pct),
  }));
export type FactoryAnalytics = z.infer<typeof factoryAnalyticsSchema>;

const statusSliceSchema = z
  .object({ count: amount, amount: amount, percentage: amount })
  .transform((s) => ({
    count: num(s.count),
    amount: num(s.amount),
    percentage: num(s.percentage),
  }));

/** Phân bổ 4 trạng thái đối soát. */
export const reconciliationBreakdownSchema = z
  .object({
    matched: statusSliceSchema,
    mismatch: statusSliceSchema,
    missing_price: statusSliceSchema,
    no_payment: statusSliceSchema,
  })
  .transform((r) => ({
    matched: r.matched,
    mismatch: r.mismatch,
    missingPrice: r.missing_price,
    noPayment: r.no_payment,
  }));
export type ReconciliationBreakdown = z.infer<typeof reconciliationBreakdownSchema>;

/** Toàn bộ payload Analytics Dashboard (1 request cho cả trang). */
export const dashboardAnalyticsDataSchema = z
  .object({
    period: periodTypeSchema,
    start_date: z.string(),
    end_date: z.string(),
    kpi: kpiSummarySchema,
    time_series: z.array(timeSeriesPointSchema),
    top_sellers: z.array(sellerAnalyticsSchema),
    factories: z.array(factoryAnalyticsSchema),
    reconciliation_status: reconciliationBreakdownSchema,
  })
  .transform((d) => ({
    period: d.period,
    startDate: d.start_date,
    endDate: d.end_date,
    kpi: d.kpi,
    timeSeries: d.time_series,
    topSellers: d.top_sellers,
    factories: d.factories,
    reconciliationStatus: d.reconciliation_status,
  }));
export type DashboardAnalyticsData = z.infer<typeof dashboardAnalyticsDataSchema>;

/** Giá trị đổ 2 dropdown lọc, lấy theo đúng dữ liệu có thật trong kỳ đang xem. */
export const dashboardFilterOptionsSchema = z
  .object({
    sellers: z.array(
      z
        .object({ seller_id: z.string(), seller_email: z.string().nullish() })
        .transform((s) => ({ sellerId: s.seller_id, sellerEmail: s.seller_email ?? "" })),
    ),
    factory_partners: z.array(z.string()),
  })
  .transform((o) => ({ sellers: o.sellers, factoryPartners: o.factory_partners }));
export type DashboardFilterOptions = z.infer<typeof dashboardFilterOptionsSchema>;

/** Query Parameters cho API Dashboard. */
export interface DashboardQueryFilter {
  period?: PeriodType | undefined;
  from?: string | undefined;
  to?: string | undefined;
  sellerId?: string | undefined;
  factoryPartner?: string | undefined;
}
