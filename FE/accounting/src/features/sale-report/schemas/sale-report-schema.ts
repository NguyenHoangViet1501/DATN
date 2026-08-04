import { z } from "zod";

/** Trạng thái job Sale report (khớp SaleReportJobStatus ở BE). */
export type SaleReportJobStatus =
  | "PENDING"
  | "RUNNING"
  | "SUCCEEDED"
  | "FAILED"
  | "CANCELLED";

/** Trạng thái job async lấy Sale report từ Oracle (client poll). */
export const saleReportJobSchema = z
  .object({
    job_id: z.string(),
    from_date: z.string().nullish(),
    to_date: z.string().nullish(),
    query_type: z.string().nullish(),
    package_count: z.number().default(0),
    status: z.string(),
    row_count: z.number().default(0),
    col_count: z.number().default(0),
    truncated: z.boolean().default(false),
    error_message: z.string().nullish(),
    created_at: z.string().nullish(),
    finished_at: z.string().nullish(),
  })
  .transform((j) => ({
    jobId: j.job_id,
    fromDate: j.from_date ?? null,
    toDate: j.to_date ?? null,
    queryType: j.query_type ?? "DATE_RANGE",
    packageCount: j.package_count ?? 0,
    status: j.status as SaleReportJobStatus,
    rowCount: j.row_count,
    colCount: j.col_count,
    truncated: j.truncated,
    errorMessage: j.error_message ?? null,
    createdAt: j.created_at ?? null,
    finishedAt: j.finished_at ?? null,
  }));
export type SaleReportJob = z.infer<typeof saleReportJobSchema>;

/**
 * Kết quả Sale report đã lưu của job: headers = tên cột theo thứ tự, rows = từng dòng (chuỗi đã
 * format), truncated = true khi số dòng chạm ngưỡng lưu (nên thu hẹp ngày).
 */
export const saleReportRawSchema = z.object({
  headers: z.array(z.string()),
  rows: z.array(z.array(z.string())),
  truncated: z.boolean(),
});
export type SaleReportRaw = z.infer<typeof saleReportRawSchema>;
