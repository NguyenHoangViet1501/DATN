import { ApiError, apiFetch } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import { importJobSchema, type ImportJob } from "../schemas/price-import-schema";

const jobEnvelope = apiEnvelope(importJobSchema);

/** POST /api/v1/price-imports — upload file CSV giá bán (async) → trả job (PENDING). */
export async function submitPriceImport(file: File): Promise<ImportJob> {
  const formData = new FormData();
  formData.append("file", file);
  const res = await apiFetch("/api/v1/price-imports", {
    method: "POST",
    body: formData,
    schema: jobEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Phản hồi import không có dữ liệu job");
  }
  return res.data;
}

/** GET /api/v1/price-imports/{jobId} — trạng thái + kết quả job (poll). */
export async function getPriceImportJob(jobId: string): Promise<ImportJob> {
  const res = await apiFetch(`/api/v1/price-imports/${encodeURIComponent(jobId)}`, {
    schema: jobEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được trạng thái job");
  }
  return res.data;
}
