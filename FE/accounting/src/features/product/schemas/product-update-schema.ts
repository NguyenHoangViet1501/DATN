import { z } from "zod";

/** Trạng thái job "Cập nhật sản phẩm" (khớp ProductUpdateStatus ở BE). */
export type ProductUpdateStatus = "PENDING" | "RUNNING" | "SUCCEEDED" | "FAILED";

/** Loại thay đổi 1 dòng lịch sử (khớp ProductUpdateAction ở BE). */
export type ProductUpdateAction =
  | "VARIANT_CREATED"
  | "VARIANT_DELETED"
  | "SKU_UPDATED"
  | "LOCATION_CREATED"
  | "LOCATION_UPDATED"
  | "PRODUCT_CREATED"
  | "CATEGORY_CREATED"
  | "SKIPPED";

/** 1 dòng lịch sử chi tiết: đã update cái gì + giá trị cũ→mới (khớp ProductUpdateJobDetailResponse). */
const productUpdateDetailSchema = z
  .object({
    action: z.string(),
    row_number: z.number().nullish(),
    shortcode: z.string().nullish(),
    sku: z.string().nullish(),
    variant_id: z.string().nullish(),
    location_id: z.string().nullish(),
    field: z.string().nullish(),
    old_value: z.string().nullish(),
    new_value: z.string().nullish(),
    note: z.string().nullish(),
    created_at: z.string().nullish(),
  })
  .transform((d) => ({
    action: d.action as ProductUpdateAction,
    rowNumber: d.row_number ?? null,
    shortcode: d.shortcode ?? null,
    sku: d.sku ?? null,
    variantId: d.variant_id ?? null,
    locationId: d.location_id ?? null,
    field: d.field ?? null,
    oldValue: d.old_value ?? null,
    newValue: d.new_value ?? null,
    note: d.note ?? null,
    createdAt: d.created_at ?? null,
  }));
export type ProductUpdateDetail = z.infer<typeof productUpdateDetailSchema>;

/** Trạng thái + kết quả 1 job cập nhật sản phẩm (khớp ProductUpdateJobResponse ở BE). */
export const productUpdateJobSchema = z
  .object({
    job_id: z.string().nullish(),
    status: z.string(),
    source_file: z.string().nullish(),
    rows_total: z.number(),
    variants_created: z.number(),
    variants_updated: z.number(),
    variants_unchanged: z.number(),
    products_created: z.number(),
    categories_created: z.number(),
    locations_created: z.number(),
    locations_updated: z.number(),
    rows_skipped: z.number(),
    error_message: z.string().nullish(),
    skipped_reasons: z.string().nullish(),
    created_at: z.string().nullish(),
    started_at: z.string().nullish(),
    finished_at: z.string().nullish(),
    details: z.array(productUpdateDetailSchema).default([]),
  })
  .transform((j) => ({
    jobId: j.job_id ?? null,
    status: j.status as ProductUpdateStatus,
    sourceFile: j.source_file ?? null,
    rowsTotal: j.rows_total,
    variantsCreated: j.variants_created,
    variantsUpdated: j.variants_updated,
    variantsUnchanged: j.variants_unchanged,
    productsCreated: j.products_created,
    categoriesCreated: j.categories_created,
    locationsCreated: j.locations_created,
    locationsUpdated: j.locations_updated,
    rowsSkipped: j.rows_skipped,
    errorMessage: j.error_message ?? null,
    skippedReasons: j.skipped_reasons ?? null,
    createdAt: j.created_at ?? null,
    startedAt: j.started_at ?? null,
    finishedAt: j.finished_at ?? null,
    details: j.details,
  }));
export type ProductUpdateJob = z.infer<typeof productUpdateJobSchema>;

/** Trang lịch sử update sản phẩm (§1.16 list shape): mỗi item 1 job, KHÔNG kèm details. */
export const productUpdateHistoryPageSchema = z
  .object({
    items: z.array(productUpdateJobSchema),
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
export type ProductUpdateHistoryPage = z.infer<typeof productUpdateHistoryPageSchema>;
