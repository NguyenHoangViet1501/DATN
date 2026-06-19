import { z } from "zod";

/** Trạng thái job "Update sản phẩm" (khớp ProductUpdateStatus ở BE). */
export type ProductUpdateStatus = "PENDING" | "RUNNING" | "SUCCEEDED" | "FAILED";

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
  }));
export type ProductUpdateJob = z.infer<typeof productUpdateJobSchema>;
