import { ApiError, apiFetch } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import { mergedImportJobSchema, type MergedImportJob } from "../schemas/merged-import-schema";

const jobEnvelope = apiEnvelope(mergedImportJobSchema);

/**
 * POST /api/v1/merged-prices/import — upload file + date_version (yyyy-MM-dd). ASYNC: trả job
 * PENDING ngay (không chờ xử lý). Poll {@link fetchMergedImportJob} để biết kết quả.
 */
export async function submitMergedImport(
  file: File,
  dateVersion: string,
): Promise<MergedImportJob> {
  const form = new FormData();
  form.append("file", file);
  form.append("date_version", dateVersion);
  const res = await apiFetch("/api/v1/merged-prices/import", {
    method: "POST",
    body: form,
    schema: jobEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Không tạo được job import giá đầy đủ");
  }
  return res.data;
}

/** GET /api/v1/merged-prices/import/{jobId} — trạng thái job để poll. */
export async function fetchMergedImportJob(jobId: string): Promise<MergedImportJob> {
  const res = await apiFetch(`/api/v1/merged-prices/import/${encodeURIComponent(jobId)}`, {
    schema: jobEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được trạng thái job import");
  }
  return res.data;
}
