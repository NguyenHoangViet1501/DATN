import { z } from "zod";

/** Trạng thái job import giá đầy đủ (async). */
export const MERGED_IMPORT_STATUS = ["PENDING", "RUNNING", "SUCCEEDED", "FAILED"] as const;
export type MergedImportStatus = (typeof MERGED_IMPORT_STATUS)[number];

/** Job import giá đầy đủ để poll. Wire snake_case → camelCase. Số đếm null khi chưa xong. */
export const mergedImportJobSchema = z
  .object({
    job_id: z.string(),
    status: z.enum(MERGED_IMPORT_STATUS),
    source_file: z.string().nullish(),
    date_version: z.string().nullish(),
    rows_total: z.number().nullish(),
    variants_priced: z.number().nullish(),
    variants_created: z.number().nullish(),
    variants_skipped_older: z.number().nullish(),
    rows_skipped: z.number().nullish(),
    error_message: z.string().nullish(),
  })
  .transform((r) => ({
    jobId: r.job_id,
    status: r.status,
    sourceFile: r.source_file ?? null,
    dateVersion: r.date_version ?? null,
    rowsTotal: r.rows_total ?? null,
    variantsPriced: r.variants_priced ?? null,
    variantsCreated: r.variants_created ?? null,
    variantsSkippedOlder: r.variants_skipped_older ?? null,
    rowsSkipped: r.rows_skipped ?? null,
    errorMessage: r.error_message ?? null,
  }));
export type MergedImportJob = z.infer<typeof mergedImportJobSchema>;
