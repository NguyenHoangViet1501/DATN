import { z } from "zod";

/** Chi tiết đối soát 1 line-item (giá mình tự tính, per-line). */
export const lineReconSchema = z
  .object({
    order_id: z.string().nullish(),
    package_id: z.string().nullish(),
    shipping_seq: z.string().nullish(),
    sku: z.string().nullish(),
    ff_sku: z.string().nullish(),
    qty: z.number().nullish(),
    tier_price: z.number().nullish(),
    print_fee: z.number().nullish(),
    priority_fee: z.number().nullish(),
    scan_fee: z.number().nullish(),
    ship_self: z.number().nullish(),
    base_line: z.number().nullish(),
    print_self: z.number().nullish(),
    tax_self: z.number().nullish(),
    tax_surcharge_self: z.number().nullish(),
    line_total: z.number().nullish(),
    priced: z.boolean(),
    note: z.string().nullish(),
    // Phiên bản giá đã dùng khi tính dòng (truy ngược): batch + file/ngày import (resolve sẵn ở BE).
    factory_batch_id: z.string().nullish(),
    promotion_batch_id: z.string().nullish(),
    factory_batch_file: z.string().nullish(),
    factory_batch_at: z.string().nullish(),
    promotion_batch_file: z.string().nullish(),
    promotion_batch_at: z.string().nullish(),
    manually_edited: z.boolean().default(false),
    tier_diff_t6_t0: z.number().nullish(),
    base_edited: z.boolean().default(false),
    ship_edited: z.boolean().default(false),
    tax_edited: z.boolean().default(false),
    scan_edited: z.boolean().default(false),
    /** Discount đang áp cho dòng: số đã sửa tay nếu có, chưa sửa thì số gốc của report. */
    discount_self: z.number().nullish(),
    discount_edited: z.boolean().default(false),
  })
  .transform((l) => ({
    orderId: l.order_id ?? null,
    packageId: l.package_id ?? null,
    shippingSeq: l.shipping_seq ?? null,
    sku: l.sku ?? null,
    ffSku: l.ff_sku ?? null,
    qty: l.qty ?? null,
    tierPrice: l.tier_price ?? null,
    printFee: l.print_fee ?? null,
    priorityFee: l.priority_fee ?? null,
    scanFee: l.scan_fee ?? null,
    shipSelf: l.ship_self ?? null,
    baseLine: l.base_line ?? null,
    printSelf: l.print_self ?? null,
    taxSelf: l.tax_self ?? null,
    taxSurcharge: l.tax_surcharge_self ?? null,
    discountSelf: l.discount_self ?? null,
    lineTotal: l.line_total ?? null,
    priced: l.priced,
    note: l.note ?? null,
    factoryBatchId: l.factory_batch_id ?? null,
    promotionBatchId: l.promotion_batch_id ?? null,
    factoryBatchFile: l.factory_batch_file ?? null,
    factoryBatchAt: l.factory_batch_at ?? null,
    promotionBatchFile: l.promotion_batch_file ?? null,
    promotionBatchAt: l.promotion_batch_at ?? null,
    manuallyEdited: l.manually_edited,
    tierDiffT6T0: l.tier_diff_t6_t0 ?? null,
    baseEdited: l.base_edited,
    shipEdited: l.ship_edited,
    taxEdited: l.tax_edited,
    scanEdited: l.scan_edited,
    discountEdited: l.discount_edited,
  }));
export type LineRecon = z.infer<typeof lineReconSchema>;

/** Kết quả import file sửa đối soát (khớp LineCorrectionSummary ở BE). */
export const lineCorrectionSummarySchema = z
  .object({
    rows_in_file: z.number(),
    lines_edited: z.number(),
    orders_affected: z.number(),
    orders_matched: z.number(),
  })
  .transform((s) => ({
    rowsInFile: s.rows_in_file,
    linesEdited: s.lines_edited,
    ordersAffected: s.orders_affected,
    ordersMatched: s.orders_matched,
  }));
export type LineCorrectionSummary = z.infer<typeof lineCorrectionSummarySchema>;

/**
 * Kết quả "đối soát lại phần lệch theo bảng giá hiện tại". Chỉ đơn chưa khớp & chưa sửa tay được
 * tính lại → {@code ordersMatched} là số đơn VỪA chuyển sang khớp.
 */
export const repriceSummarySchema = z
  .object({
    orders_scanned: z.number(),
    orders_priced_now: z.number(),
    orders_still_missing_price: z.number(),
    orders_changed: z.number(),
    orders_matched: z.number(),
    orders_skipped_manual: z.number(),
  })
  .transform((s) => ({
    ordersScanned: s.orders_scanned,
    ordersPricedNow: s.orders_priced_now,
    ordersStillMissingPrice: s.orders_still_missing_price,
    ordersChanged: s.orders_changed,
    ordersMatched: s.orders_matched,
    ordersSkippedManual: s.orders_skipped_manual,
  }));
export type RepriceSummary = z.infer<typeof repriceSummarySchema>;

/** Danh sách kết quả đối soát PER-LINE đã lưu (cho trang chi tiết, ghép theo line key). */
export const lineReconListSchema = z.array(lineReconSchema);
export type LineReconList = z.infer<typeof lineReconListSchema>;

export type ReconStatus = "MATCHED" | "MISMATCH" | "MISSING_PRICE" | "NO_PAYMENT";

/** Đối soát 1 order: self (mình tính) vs seller_paid (report). */
export const orderReconSchema = z
  .object({
    order_id: z.string(),
    seller_id: z.string().nullish(),
    seller_tier: z.number().nullish(),
    partner_name: z.string().nullish(),
    payment_date: z.string().nullish(),
    seller_paid_system: z.number().nullish(),
    self_total: z.number().nullish(),
    base_self: z.number().nullish(),
    ship_self: z.number().nullish(),
    scan_self: z.number().nullish(),
    tax_self: z.number().nullish(),
    base_system: z.number().nullish(),
    ship_system: z.number().nullish(),
    tax_system: z.number().nullish(),
    discount: z.number().nullish(),
    buyer_paid_self: z.number().nullish(),
    buyer_paid_actual: z.number().nullish(),
    diff: z.number().nullish(),
    status: z.string(),
    note: z.string().nullish(),
    seller_paid_only: z.boolean().default(false),
    tier_edited: z.boolean().default(false),
    lines: z.array(lineReconSchema).default([]),
  })
  .transform((o) => ({
    orderId: o.order_id,
    sellerId: o.seller_id ?? null,
    sellerTier: o.seller_tier ?? null,
    partnerName: o.partner_name ?? null,
    paymentDate: o.payment_date ?? null,
    sellerPaidSystem: o.seller_paid_system ?? null,
    selfTotal: o.self_total ?? null,
    baseSelf: o.base_self ?? null,
    shipSelf: o.ship_self ?? null,
    scanSelf: o.scan_self ?? null,
    taxSelf: o.tax_self ?? null,
    baseSystem: o.base_system ?? null,
    shipSystem: o.ship_system ?? null,
    taxSystem: o.tax_system ?? null,
    discount: o.discount ?? null,
    buyerPaidSelf: o.buyer_paid_self ?? null,
    buyerPaidActual: o.buyer_paid_actual ?? null,
    diff: o.diff ?? null,
    status: o.status as ReconStatus,
    note: o.note ?? null,
    sellerPaidOnly: o.seller_paid_only,
    tierEdited: o.tier_edited,
    lines: o.lines,
  }));
export type OrderRecon = z.infer<typeof orderReconSchema>;

const revenueByDaySchema = z
  .object({
    payment_day: z.string().nullish(),
    order_count: z.number(),
    seller_paid_total: z.number().nullish(),
  })
  .transform((b) => ({
    paymentDay: b.payment_day ?? null,
    orderCount: b.order_count,
    sellerPaidTotal: b.seller_paid_total ?? null,
  }));

const reconciliationSchema = z
  .object({
    revenue: z
      .object({
        by_day: z.array(revenueByDaySchema).default([]),
        grand_total: z.number().nullish(),
      })
      .transform((r) => ({ byDay: r.by_day, grandTotal: r.grand_total ?? null })),
    orders: z
      .object({
        items: z.array(orderReconSchema).default([]),
        page: z.number(),
        size: z.number(),
        total_elements: z.number(),
        total_pages: z.number(),
        buyer_paid_self_total: z.number().nullish(),
        buyer_paid_actual_total: z.number().nullish(),
        diff_total: z.number().nullish(),
        seller_paid_system_total: z.number().nullish(),
      })
      .transform((o) => ({
        items: o.items,
        page: o.page,
        size: o.size,
        totalElements: o.total_elements,
        totalPages: o.total_pages,
        buyerPaidSelfTotal: o.buyer_paid_self_total ?? null,
        buyerPaidActualTotal: o.buyer_paid_actual_total ?? null,
        diffTotal: o.diff_total ?? null,
        sellerPaidSystemTotal: o.seller_paid_system_total ?? null,
      })),
  })
  .transform((r) => ({ revenue: r.revenue, orders: r.orders }));

/** Kết quả API 1 bước: thông tin import + đối soát. */
export const importReconcileSchema = z
  .object({
    job_id: z.string().nullish(),
    source_file: z.string().nullish(),
    rows_total: z.number(),
    rows_imported: z.number(),
    rows_skipped: z.number(),
    reconciliation: reconciliationSchema,
  })
  .transform((d) => ({
    jobId: d.job_id ?? null,
    sourceFile: d.source_file ?? null,
    rowsTotal: d.rows_total,
    rowsImported: d.rows_imported,
    rowsSkipped: d.rows_skipped,
    reconciliation: d.reconciliation,
  }));
export type ImportReconcile = z.infer<typeof importReconcileSchema>;

/** Trang kết quả đối soát ĐÃ LƯU (snapshot order-level, lines rỗng) — cho trang chi tiết import. */
export const orderReconResultsPageSchema = z
  .object({
    items: z.array(orderReconSchema).default([]),
    page: z.number(),
    size: z.number(),
    total_elements: z.number(),
    total_pages: z.number(),
    buyer_paid_self_total: z.number().nullish(),
    buyer_paid_actual_total: z.number().nullish(),
    diff_total: z.number().nullish(),
    seller_paid_system_total: z.number().nullish(),
    tier_diff_t6_t0_total: z.number().nullish(),
  })
  .transform((p) => ({
    items: p.items,
    page: p.page,
    size: p.size,
    totalElements: p.total_elements,
    totalPages: p.total_pages,
    buyerPaidSelfTotal: p.buyer_paid_self_total ?? null,
    buyerPaidActualTotal: p.buyer_paid_actual_total ?? null,
    diffTotal: p.diff_total ?? null,
    sellerPaidSystemTotal: p.seller_paid_system_total ?? null,
    tierDiffT6T0Total: p.tier_diff_t6_t0_total ?? null,
  }));
export type OrderReconResultsPage = z.infer<typeof orderReconResultsPageSchema>;

/** Báo cáo theo seller của 1 job. */
export const sellerSummarySchema = z
  .object({
    seller_id: z.string().nullish(),
    seller_email: z.string().nullish(),
    buyer_paid_self: z.number().nullish(),
    seller_paid_system: z.number().nullish(),
    buyer_paid_actual: z.number().nullish(),
    tier_diff_t6_t0: z.number().nullish(),
    note: z.string().nullish(),
    daily_self: z.record(z.string(), z.number()).nullish(),
  })
  .transform((s) => ({
    sellerId: s.seller_id ?? null,
    sellerEmail: s.seller_email ?? null,
    buyerPaidSelf: s.buyer_paid_self ?? null,
    sellerPaidSystem: s.seller_paid_system ?? null,
    buyerPaidActual: s.buyer_paid_actual ?? null,
    tierDiffT6T0: s.tier_diff_t6_t0 ?? null,
    note: s.note ?? "",
    // Giá "tự tính" theo ngày (key = ngày ISO yyyy-MM-dd). Rỗng → không có cột ngày.
    dailySelf: s.daily_self ?? {},
  }));
export type SellerSummary = z.infer<typeof sellerSummarySchema>;

export const sellerSummaryListSchema = z.array(sellerSummarySchema);
export type SellerSummaryList = z.infer<typeof sellerSummaryListSchema>;

/** Báo cáo Seller theo ngày của 1 job. */
export const sellerDailySummarySchema = z
  .object({
    day: z.string(),
    seller_id: z.string().nullish(),
    buyer_paid_self: z.number().nullish(),
    buyer_paid_actual: z.number().nullish(),
    diff: z.number().nullish(),
    note: z.string().nullish(),
  })
  .transform((s) => ({
    day: s.day,
    sellerId: s.seller_id ?? null,
    buyerPaidSelf: s.buyer_paid_self ?? null,
    buyerPaidActual: s.buyer_paid_actual ?? null,
    diff: s.diff ?? null,
    note: s.note ?? "",
  }));
export type SellerDailySummary = z.infer<typeof sellerDailySummarySchema>;

export const sellerDailySummaryListSchema = z.array(sellerDailySummarySchema);
export type SellerDailySummaryList = z.infer<typeof sellerDailySummaryListSchema>;

export const factorySummarySchema = z
  .object({
    partner_name: z.string().nullish(),
    total_quantity: z.number().nullish(),
    total_revenue: z.number().nullish(),
    refund_quantity: z.number().nullish(),
    amount_refund: z.number().nullish(),
  })
  .transform((f) => ({
    partnerName: f.partner_name ?? null,
    totalQuantity: f.total_quantity ?? 0,
    totalRevenue: f.total_revenue ?? 0,
    refundQuantity: f.refund_quantity ?? 0,
    amountRefund: f.amount_refund ?? 0,
  }));
export type FactorySummary = z.infer<typeof factorySummarySchema>;

export const factorySummaryListSchema = z.array(factorySummarySchema);
export type FactorySummaryList = z.infer<typeof factorySummaryListSchema>;

/** 1 dòng báo cáo Check detail (đối soát theo order, sup đã gom theo tag). */
export const checkDetailRowSchema = z
  .object({
    order_id: z.string().nullish(),
    seller_id: z.string().nullish(),
    buyer_paid_self: z.number().nullish(),
    buyer_paid_actual: z.number().nullish(),
    cl: z.number().nullish(),
    total_self_with_fee: z.number().nullish(),
    buyer_paid_cms: z.number().nullish(),
    diff_self_cms: z.number().nullish(),
    note: z.string().nullish(),
    payment_date: z.string().nullish(),
    sup: z.string().nullish(),
    scanlabel: z.number().nullish(),
    discount: z.number().nullish(),
    seller_paid_report: z.number().nullish(),
  })
  .transform((r) => ({
    orderId: r.order_id ?? null,
    sellerId: r.seller_id ?? null,
    buyerPaidSelf: r.buyer_paid_self ?? null,
    buyerPaidActual: r.buyer_paid_actual ?? null,
    cl: r.cl ?? null,
    totalSelfWithFee: r.total_self_with_fee ?? null,
    buyerPaidCms: r.buyer_paid_cms ?? null,
    diffSelfCms: r.diff_self_cms ?? null,
    note: r.note ?? null,
    paymentDate: r.payment_date ?? null,
    sup: r.sup ?? null,
    scanlabel: r.scanlabel ?? null,
    discount: r.discount ?? null,
    sellerPaidReport: r.seller_paid_report ?? null,
  }));
export type CheckDetailRow = z.infer<typeof checkDetailRowSchema>;

export const checkDetailListSchema = z.array(checkDetailRowSchema);
export type CheckDetailList = z.infer<typeof checkDetailListSchema>;

/** Tổng các cột tiền trên TOÀN BỘ orders (không theo trang) — cho hàng TỔNG luôn đúng. */
const checkDetailGrandTotalsSchema = z
  .object({
    buyer_paid_self: z.number().nullish(),
    buyer_paid_actual: z.number().nullish(),
    cl: z.number().nullish(),
    total_self_with_fee: z.number().nullish(),
    buyer_paid_cms: z.number().nullish(),
    diff_self_cms: z.number().nullish(),
    scanlabel: z.number().nullish(),
    discount: z.number().nullish(),
    seller_paid_report: z.number().nullish(),
  })
  .transform((t) => ({
    buyerPaidSelf: t.buyer_paid_self ?? 0,
    buyerPaidActual: t.buyer_paid_actual ?? 0,
    cl: t.cl ?? 0,
    totalSelfWithFee: t.total_self_with_fee ?? 0,
    buyerPaidCms: t.buyer_paid_cms ?? 0,
    diffSelfCms: t.diff_self_cms ?? 0,
    scanlabel: t.scanlabel ?? 0,
    discount: t.discount ?? 0,
    sellerPaidReport: t.seller_paid_report ?? 0,
  }));
export type CheckDetailGrandTotals = z.infer<typeof checkDetailGrandTotalsSchema>;

/** Trang kết quả Check detail phân trang (server-side). */
export const checkDetailPageSchema = z
  .object({
    items: z.array(checkDetailRowSchema).default([]),
    page: z.number(),
    size: z.number(),
    total_elements: z.number(),
    total_pages: z.number(),
    grand_totals: checkDetailGrandTotalsSchema,
    all_seller_ids: z.array(z.string()).default([]),
    all_notes: z.array(z.string()).default([]),
    all_sups: z.array(z.string()).default([]),
    all_payment_dates: z.array(z.string()).default([]),
    all_buyer_paid_selfs: z.array(z.number()).default([]),
    all_buyer_paid_actuals: z.array(z.number()).default([]),
    all_cls: z.array(z.number()).default([]),
    all_total_self_with_fees: z.array(z.number()).default([]),
    all_buyer_paid_cmss: z.array(z.number()).default([]),
    all_diff_self_cmss: z.array(z.number()).default([]),
    all_scanlabels: z.array(z.number()).default([]),
    all_discounts: z.array(z.number()).default([]),
    all_seller_paid_reports: z.array(z.number()).default([]),
  })
  .transform((p) => ({
    items: p.items,
    page: p.page,
    size: p.size,
    totalElements: p.total_elements,
    totalPages: p.total_pages,
    grandTotals: p.grand_totals,
    allSellerIds: p.all_seller_ids,
    allNotes: p.all_notes,
    allSups: p.all_sups,
    allPaymentDates: p.all_payment_dates,
    allBuyerPaidSelfs: p.all_buyer_paid_selfs,
    allBuyerPaidActuals: p.all_buyer_paid_actuals,
    allCls: p.all_cls,
    allTotalSelfWithFees: p.all_total_self_with_fees,
    allBuyerPaidCmss: p.all_buyer_paid_cmss,
    allDiffSelfCmss: p.all_diff_self_cmss,
    allScanlabels: p.all_scanlabels,
    allDiscounts: p.all_discounts,
    allSellerPaidReports: p.all_seller_paid_reports,
  }));
export type CheckDetailPage = z.infer<typeof checkDetailPageSchema>;
