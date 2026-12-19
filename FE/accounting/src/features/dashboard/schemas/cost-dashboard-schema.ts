import { z } from "zod";

/** BigDecimal ở BE serialize thành số JSON; null = không so được (vd kỳ trước bằng 0). */
const money = z.number();
const nullableNumber = z
  .number()
  .nullish()
  .transform((v) => v ?? null);

const kpiSchema = z
  .object({
    packages: z.number(),
    matched: z.number(),
    mismatch: z.number(),
    no_info: z.number(),
    missing_price: z.number(),
    match_rate_pct: money,
    workshop_total: money,
    self_total: money,
    overcharged: money,
    undercharged: money,
    net_diff: money,
    refund_total: money,
    workshop_total_change_pct: nullableNumber,
    overcharged_change_pct: nullableNumber,
    match_rate_change_pts: nullableNumber,
  })
  .transform((k) => ({
    packages: k.packages,
    matched: k.matched,
    mismatch: k.mismatch,
    noInfo: k.no_info,
    missingPrice: k.missing_price,
    matchRatePct: k.match_rate_pct,
    workshopTotal: k.workshop_total,
    selfTotal: k.self_total,
    overcharged: k.overcharged,
    undercharged: k.undercharged,
    netDiff: k.net_diff,
    refundTotal: k.refund_total,
    workshopTotalChangePct: k.workshop_total_change_pct,
    overchargedChangePct: k.overcharged_change_pct,
    matchRateChangePts: k.match_rate_change_pts,
  }));

const trendSchema = z
  .object({
    label: z.string(),
    workshop_total: money,
    self_total: money,
    overcharged: money,
    undercharged: money,
  })
  .transform((t) => ({
    label: t.label,
    workshopTotal: t.workshop_total,
    selfTotal: t.self_total,
    overcharged: t.overcharged,
    undercharged: t.undercharged,
  }));

const componentSchema = z.object({
  component: z.enum(["BASE", "SHIP", "LABEL", "TAX"]),
  packages: z.number(),
  overcharged: money,
  undercharged: money,
});

const workshopSchema = z
  .object({
    workshop: z.string(),
    packages: z.number(),
    mismatch: z.number(),
    mismatch_rate_pct: money,
    workshop_total: money,
    overcharged: money,
    undercharged: money,
  })
  .transform((w) => ({
    workshop: w.workshop,
    packages: w.packages,
    mismatch: w.mismatch,
    mismatchRatePct: w.mismatch_rate_pct,
    workshopTotal: w.workshop_total,
    overcharged: w.overcharged,
    undercharged: w.undercharged,
  }));

const invoiceSchema = z
  .object({
    invoice_no: z.string(),
    workshop: z.string(),
    packages: z.number(),
    mismatch: z.number(),
    overcharged: money,
    net_diff: money,
  })
  .transform((i) => ({
    invoiceNo: i.invoice_no,
    workshop: i.workshop,
    packages: i.packages,
    mismatch: i.mismatch,
    overcharged: i.overcharged,
    netDiff: i.net_diff,
  }));

const profitRowSchema = z
  .object({
    key: z.string(),
    orders: z.number(),
    revenue: money,
    cost: money,
    profit: money,
    margin_pct: money,
  })
  .transform((r) => ({ ...r, marginPct: r.margin_pct }));

const profitSchema = z
  .object({
    orders: z.number(),
    revenue_orders: z.number(),
    revenue_self: money,
    cost_self: money,
    profit_self: money,
    margin_self_pct: money,
    actual_orders: z.number(),
    revenue_actual: money,
    cost_actual: money,
    profit_actual: money,
    margin_actual_pct: money,
    trend: z.array(z.object({ label: z.string(), revenue: money, cost: money, profit: money })),
    sellers: z.array(profitRowSchema),
    low_margin_sellers: z.array(profitRowSchema),
    workshops: z.array(profitRowSchema),
  })
  .transform((p) => ({
    orders: p.orders,
    revenueOrders: p.revenue_orders,
    revenueSelf: p.revenue_self,
    costSelf: p.cost_self,
    profitSelf: p.profit_self,
    marginSelfPct: p.margin_self_pct,
    actualOrders: p.actual_orders,
    revenueActual: p.revenue_actual,
    costActual: p.cost_actual,
    profitActual: p.profit_actual,
    marginActualPct: p.margin_actual_pct,
    trend: p.trend,
    sellers: p.sellers,
    lowMarginSellers: p.low_margin_sellers,
    workshops: p.workshops,
  }));

export const costAnalyticsSchema = z
  .object({
    period: z.string(),
    start_date: z.string(),
    end_date: z.string(),
    kpi: kpiSchema,
    trend: z.array(trendSchema),
    components: z.array(componentSchema),
    workshops: z.array(workshopSchema),
    invoices: z.array(invoiceSchema),
    profit: profitSchema,
    options: z.object({ workshops: z.array(z.string()), sellers: z.array(z.string()) }),
  })
  .transform((d) => ({
    period: d.period,
    startDate: d.start_date,
    endDate: d.end_date,
    kpi: d.kpi,
    trend: d.trend,
    components: d.components,
    workshops: d.workshops,
    invoices: d.invoices,
    profit: d.profit,
    options: d.options,
  }));

export type CostAnalytics = z.infer<typeof costAnalyticsSchema>;
export type CostKpi = CostAnalytics["kpi"];
export type CostTrendPoint = CostAnalytics["trend"][number];
export type CostComponentDiff = CostAnalytics["components"][number];
export type CostWorkshopRow = CostAnalytics["workshops"][number];
export type CostInvoiceRow = CostAnalytics["invoices"][number];
export type CostProfit = CostAnalytics["profit"];
export type ProfitRow = CostProfit["sellers"][number];

export interface CostAnalyticsFilter {
  period?: string | undefined;
  from?: string | undefined;
  to?: string | undefined;
  sellerId?: string | undefined;
  workshop?: string | undefined;
}
