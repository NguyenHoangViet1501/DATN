import { z } from "zod";

/** Trạng thái job import giá bán (khớp PriceImportStatus ở BE). */
export type ImportStatus = "PENDING" | "RUNNING" | "SUCCEEDED" | "FAILED";

/** 1 mục chi tiết job: product/variant tạo mới hoặc dòng bị bỏ qua. */
const jobDetailSchema = z
  .object({
    type: z.string(),
    shortcode: z.string().nullish(),
    product_name: z.string().nullish(),
    size_name: z.string().nullish(),
    color_name: z.string().nullish(),
    location_id: z.string().nullish(),
    sku: z.string().nullish(),
    variant_id: z.string().nullish(),
    row_number: z.number().nullish(),
    reason: z.string().nullish(),
  })
  .transform((d) => ({
    type: d.type,
    shortcode: d.shortcode,
    productName: d.product_name,
    sizeName: d.size_name,
    colorName: d.color_name,
    locationId: d.location_id,
    sku: d.sku,
    variantId: d.variant_id,
    rowNumber: d.row_number,
    reason: d.reason,
  }));
export type ImportJobDetail = z.infer<typeof jobDetailSchema>;

export const importJobSchema = z
  .object({
    job_id: z.string().nullish(),
    status: z.string(),
    source_file: z.string().nullish(),
    price_source: z.string().nullish(),
    revoked_at: z.string().nullish(),
    apply_from: z.string().nullish(),
    apply_to: z.string().nullish(),
    location_id: z.string().nullish(),
    rows_total: z.number(),
    variants_priced: z.number(),
    variants_created: z.number(),
    products_created: z.number(),
    rows_skipped: z.number(),
    error_message: z.string().nullish(),
    created_at: z.string().nullish(),
    started_at: z.string().nullish(),
    finished_at: z.string().nullish(),
    details: z.array(jobDetailSchema).default([]),
  })
  .transform((j) => ({
    jobId: j.job_id ?? null,
    status: j.status as ImportStatus,
    sourceFile: j.source_file ?? null,
    priceSource: j.price_source ?? null,
    revokedAt: j.revoked_at ?? null,
    applyFrom: j.apply_from ?? null,
    applyTo: j.apply_to ?? null,
    locationId: j.location_id ?? null,
    rowsTotal: j.rows_total,
    variantsPriced: j.variants_priced,
    variantsCreated: j.variants_created,
    productsCreated: j.products_created,
    rowsSkipped: j.rows_skipped,
    errorMessage: j.error_message ?? null,
    createdAt: j.created_at ?? null,
    startedAt: j.started_at ?? null,
    finishedAt: j.finished_at ?? null,
    details: j.details,
  }));
export type ImportJob = z.infer<typeof importJobSchema>;

/** Kết quả import giá tier 6 (đồng bộ, khớp Tier6ImportResultResponse ở BE). */
export const tier6ImportResultSchema = z
  .object({
    rows_total: z.number(),
    rows_skipped: z.number(),
    variants_priced: z.number(),
    sku_not_found: z.number(),
  })
  .transform((r) => ({
    rowsTotal: r.rows_total,
    rowsSkipped: r.rows_skipped,
    variantsPriced: r.variants_priced,
    skuNotFound: r.sku_not_found,
  }));
export type Tier6ImportResult = z.infer<typeof tier6ImportResultSchema>;

/** Trang lịch sử import (§1.16 list shape): mỗi item là 1 job, KHÔNG kèm details. */
export const importHistoryPageSchema = z
  .object({
    items: z.array(importJobSchema),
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
export type ImportHistoryPage = z.infer<typeof importHistoryPageSchema>;
