import { z } from "zod";

/** Trạng thái job import giá trả sup (khớp PriceImportStatus ở BE). */
export type SupplierImportStatus = "PENDING" | "RUNNING" | "SUCCEEDED" | "FAILED";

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
export type SupplierImportJobDetail = z.infer<typeof jobDetailSchema>;

/** Job import bảng giá trả sup (khớp SupplierImportJobResponse ở BE). */
export const supplierImportJobSchema = z
  .object({
    job_id: z.string().nullish(),
    status: z.string(),
    source_file: z.string().nullish(),
    apply_from: z.string().nullish(),
    apply_to: z.string().nullish(),
    revoked_at: z.string().nullish(),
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
    status: j.status as SupplierImportStatus,
    sourceFile: j.source_file ?? null,
    applyFrom: j.apply_from ?? null,
    applyTo: j.apply_to ?? null,
    revokedAt: j.revoked_at ?? null,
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
export type SupplierImportJob = z.infer<typeof supplierImportJobSchema>;

/** Trang lịch sử import (§1.16 list shape): mỗi item là 1 job, KHÔNG kèm details. */
export const supplierImportHistoryPageSchema = z
  .object({
    items: z.array(supplierImportJobSchema),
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
export type SupplierImportHistoryPage = z.infer<typeof supplierImportHistoryPageSchema>;
