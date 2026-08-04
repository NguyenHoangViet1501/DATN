import { z } from "zod";

/** Trạng thái job import Sale report (khớp SaleReportImportStatus ở BE). */
export type SaleReportImportStatus = "PENDING" | "RUNNING" | "SUCCEEDED" | "FAILED";

export const saleReportImportJobSchema = z
  .object({
    job_id: z.string().nullish(),
    status: z.string(),
    source_file: z.string().nullish(),
    rows_total: z.number(),
    rows_imported: z.number(),
    rows_skipped: z.number(),
    error_message: z.string().nullish(),
    skipped_reasons: z.string().nullish(),
    completed: z.boolean().default(false),
    completed_at: z.string().nullish(),
    created_at: z.string().nullish(),
    started_at: z.string().nullish(),
    finished_at: z.string().nullish(),
    status_counts: z.record(z.string(), z.number()).default({}),
  })
  .transform((j) => ({
    jobId: j.job_id ?? null,
    status: j.status as SaleReportImportStatus,
    statusCounts: j.status_counts,
    sourceFile: j.source_file ?? null,
    rowsTotal: j.rows_total,
    rowsImported: j.rows_imported,
    rowsSkipped: j.rows_skipped,
    errorMessage: j.error_message ?? null,
    skippedReasons: j.skipped_reasons ?? null,
    completed: j.completed,
    completedAt: j.completed_at ?? null,
    createdAt: j.created_at ?? null,
    startedAt: j.started_at ?? null,
    finishedAt: j.finished_at ?? null,
  }));
export type SaleReportImportJob = z.infer<typeof saleReportImportJobSchema>;

/** Trang lịch sử import (mỗi item = 1 job). */
export const saleReportImportHistoryPageSchema = z
  .object({
    items: z.array(saleReportImportJobSchema),
    page: z.number(),
    size: z.number(),
    total_elements: z.number(),
    total_pages: z.number(),
  })
  .transform((p) => ({
    items: p.items,
    page: p.page,
    size: p.size,
    totalElements: p.total_elements,
    totalPages: p.total_pages,
  }));
export type SaleReportImportHistoryPage = z.infer<typeof saleReportImportHistoryPageSchema>;

/** 1 line-item (dữ liệu lưu DB). */
const saleReportLineSchema = z
  .object({
    package_id: z.string().nullish(),
    shipping_seq: z.string().nullish(),
    sku: z.string().nullish(),
    ff_sku: z.string().nullish(),
    product_name: z.string().nullish(),
    qty: z.number().nullish(),
    side: z.string().nullish(),
    addons: z.string().nullish(),
    production_method: z.string().nullish(),
    shipping_method: z.string().nullish(),
    shipping_group: z.string().nullish(),
    add_state: z.string().nullish(),
    zip_code: z.string().nullish(),
    seller_paid: z.number().nullish(),
    system_base_cost: z.number().nullish(),
    system_shipping_fee: z.number().nullish(),
    system_tax: z.number().nullish(),
    buyer_paid: z.number().nullish(),
    refund_amount: z.number().nullish(),
    payment_date: z.string().nullish(),
    order_date: z.string().nullish(),
    tracking_code: z.string().nullish(),
    discount: z.number().nullish(),
  })
  .transform((l) => ({
    packageId: l.package_id ?? null,
    shippingSeq: l.shipping_seq ?? null,
    sku: l.sku ?? null,
    ffSku: l.ff_sku ?? null,
    productName: l.product_name ?? null,
    qty: l.qty ?? null,
    side: l.side ?? null,
    addons: l.addons ?? null,
    productionMethod: l.production_method ?? null,
    shippingMethod: l.shipping_method ?? null,
    shippingGroup: l.shipping_group ?? null,
    addState: l.add_state ?? null,
    zipCode: l.zip_code ?? null,
    sellerPaid: l.seller_paid ?? null,
    systemBaseCost: l.system_base_cost ?? null,
    systemShippingFee: l.system_shipping_fee ?? null,
    systemTax: l.system_tax ?? null,
    buyerPaid: l.buyer_paid ?? null,
    refundAmount: l.refund_amount ?? null,
    paymentDate: l.payment_date ?? null,
    orderDate: l.order_date ?? null,
    trackingCode: l.tracking_code ?? null,
    discount: l.discount ?? null,
  }));
export type SaleReportLine = z.infer<typeof saleReportLineSchema>;

/** 1 order (gom line-item) + tổng. */
const saleReportOrderSchema = z
  .object({
    order_id: z.string(),
    seller_id: z.string().nullish(),
    seller_email: z.string().nullish(),
    partner_name: z.string().nullish(),
    location_id: z.string().nullish(),
    status: z.string().nullish(),
    country: z.string().nullish(),
    payment_date: z.string().nullish(),
    line_count: z.number(),
    qty_total: z.number(),
    seller_paid_total: z.number().nullish(),
    system_base_cost_total: z.number().nullish(),
    system_shipping_fee_total: z.number().nullish(),
    system_tax_total: z.number().nullish(),
    line_items: z.array(saleReportLineSchema).default([]),
  })
  .transform((o) => ({
    orderId: o.order_id,
    sellerId: o.seller_id ?? null,
    sellerEmail: o.seller_email ?? null,
    partnerName: o.partner_name ?? null,
    locationId: o.location_id ?? null,
    status: o.status ?? null,
    country: o.country ?? null,
    paymentDate: o.payment_date ?? null,
    lineCount: o.line_count,
    qtyTotal: o.qty_total,
    sellerPaidTotal: o.seller_paid_total ?? null,
    systemBaseCostTotal: o.system_base_cost_total ?? null,
    systemShippingFeeTotal: o.system_shipping_fee_total ?? null,
    systemTaxTotal: o.system_tax_total ?? null,
    lineItems: o.line_items,
  }));
export type SaleReportOrder = z.infer<typeof saleReportOrderSchema>;

/** Trang order của 1 lần import. */
export const saleReportOrderPageSchema = z
  .object({
    items: z.array(saleReportOrderSchema),
    page: z.number(),
    size: z.number(),
    total_elements: z.number(),
    total_pages: z.number(),
  })
  .transform((p) => ({
    items: p.items,
    page: p.page,
    size: p.size,
    totalElements: p.total_elements,
    totalPages: p.total_pages,
  }));
export type SaleReportOrderPage = z.infer<typeof saleReportOrderPageSchema>;
