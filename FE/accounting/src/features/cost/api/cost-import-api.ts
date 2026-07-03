import { ApiError, apiFetch } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import {
  costImportHistoryPageSchema,
  costImportJobSchema,
  costRecordPageSchema,
  workshopApplyResultSchema,
  type CostImportHistoryPage,
  type CostImportJob,
  type CostRecordPage,
  type WorkshopApplyResult,
} from "../schemas/cost-import-schema";

const jobEnvelope = apiEnvelope(costImportJobSchema);
const historyEnvelope = apiEnvelope(costImportHistoryPageSchema);
const recordPageEnvelope = apiEnvelope(costRecordPageSchema);

/**
 * POST /api/v1/cost-report-imports — upload CSV report (async) → trả job (PENDING). Kèm file xưởng
 * (template) tùy chọn để áp luôn sau import.
 */
export async function submitCostReportImport(
  file: File,
  workshopFile?: File | null,
): Promise<CostImportJob> {
  const formData = new FormData();
  formData.append("file", file);
  if (workshopFile) {
    formData.append("workshopFile", workshopFile);
  }
  const res = await apiFetch("/api/v1/cost-report-imports", {
    method: "POST",
    body: formData,
    schema: jobEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Phản hồi import không có dữ liệu job");
  }
  return res.data;
}

/** POST /api/v1/cost-report-imports/{jobId}/workshop-costs — bổ sung file xưởng, trả số khớp/không khớp. */
export async function supplementWorkshopCosts(
  jobId: string,
  file: File,
): Promise<WorkshopApplyResult> {
  const formData = new FormData();
  formData.append("file", file);
  const res = await apiFetch(
    `/api/v1/cost-report-imports/${encodeURIComponent(jobId)}/workshop-costs`,
    { method: "POST", body: formData, schema: apiEnvelope(workshopApplyResultSchema) },
  );
  if (!res.data) {
    throw new ApiError(500, "Phản hồi bổ sung xưởng không có dữ liệu");
  }
  return res.data;
}

/** GET /api/v1/cost-report-imports/{jobId} — trạng thái + kết quả job (poll). */
export async function getCostReportImportJob(jobId: string): Promise<CostImportJob> {
  const res = await apiFetch(`/api/v1/cost-report-imports/${encodeURIComponent(jobId)}`, {
    schema: jobEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được trạng thái job");
  }
  return res.data;
}

/** GET /api/v1/cost-report-imports — lịch sử import phân trang, lọc theo khoảng ngày (yyyy-MM-dd). */
export async function fetchCostReportImports(
  page: number,
  size: number,
  from: string,
  to: string,
): Promise<CostImportHistoryPage> {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (from) {
    params.set("from", from);
  }
  if (to) {
    params.set("to", to);
  }
  const res = await apiFetch(`/api/v1/cost-report-imports?${params.toString()}`, {
    schema: historyEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được lịch sử import");
  }
  return res.data;
}

/**
 * GET /api/v1/cost-report-imports/{jobId}/records — dữ liệu giá vốn đã lưu (phân trang phẳng). Lọc
 * theo orderId, trạng thái đối soát (MATCHED/MISMATCH/NO_INFO), và khoảng payment_date (yyyy-MM-dd).
 */
export async function fetchCostRecords(
  jobId: string,
  page: number,
  size: number,
  filters?: { orderId?: string; status?: string; from?: string; to?: string },
): Promise<CostRecordPage> {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (filters?.orderId) {
    params.set("orderId", filters.orderId);
  }
  if (filters?.status) {
    params.set("status", filters.status);
  }
  if (filters?.from) {
    params.set("from", filters.from);
  }
  if (filters?.to) {
    params.set("to", filters.to);
  }
  const res = await apiFetch(
    `/api/v1/cost-report-imports/${encodeURIComponent(jobId)}/records?${params.toString()}`,
    { schema: recordPageEnvelope },
  );
  if (!res.data) {
    throw new ApiError(500, "Không lấy được dữ liệu import");
  }
  return res.data;
}
