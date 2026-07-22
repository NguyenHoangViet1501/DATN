import { ApiError, apiDownload, apiFetch, type DownloadResult } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import {
  saleReportJobSchema,
  saleReportRawSchema,
  type SaleReportJob,
  type SaleReportRaw,
} from "../schemas/sale-report-schema";

const jobEnvelope = apiEnvelope(saleReportJobSchema);
const rawEnvelope = apiEnvelope(saleReportRawSchema);

/** Query Oracle nặng → timeout dài (kết quả tải về có thể vài MB). */
const RESULT_TIMEOUT_MS = 120_000;

/** POST /api/v1/sale-report/jobs — tạo job async lấy Sale report theo khoảng ngày (yyyy-MM-dd). */
export async function submitSaleReportJob(from: string, to: string): Promise<SaleReportJob> {
  const res = await apiFetch("/api/v1/sale-report/jobs", {
    method: "POST",
    body: { from, to },
    schema: jobEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Không tạo được job Sale report");
  }
  return res.data;
}

/** POST /api/v1/sale-report/jobs/import-packages — tạo job async lấy Sale report theo file Package IDs. */
export async function submitPackageSaleReportJob(file: File): Promise<SaleReportJob> {
  const body = new FormData();
  body.append("file", file);
  const res = await apiFetch("/api/v1/sale-report/jobs/import-packages", {
    method: "POST",
    body,
    schema: jobEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Không tạo được job Sale report theo Package ID");
  }
  return res.data;
}

/** GET /api/v1/sale-report/jobs/{id} — trạng thái job (poll). */
export async function fetchSaleReportJob(jobId: string): Promise<SaleReportJob> {
  const res = await apiFetch(`/api/v1/sale-report/jobs/${encodeURIComponent(jobId)}`, {
    schema: jobEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được trạng thái job");
  }
  return res.data;
}

/** POST /api/v1/sale-report/jobs/{id}/cancel — hủy job (dừng query Oracle nếu đang chạy). */
export async function cancelSaleReportJob(jobId: string): Promise<SaleReportJob> {
  const res = await apiFetch(`/api/v1/sale-report/jobs/${encodeURIComponent(jobId)}/cancel`, {
    method: "POST",
    schema: jobEnvelope,
    // st.cancel() có thể chờ Oracle phản hồi break → cho timeout rộng hơn mặc định 10s.
    timeoutMs: 60_000,
  });
  if (!res.data) {
    throw new ApiError(500, "Không hủy được job");
  }
  return res.data;
}

/** GET /api/v1/sale-report/jobs/{id}/result — kết quả đã lưu (headers + rows) khi job SUCCEEDED. */
export async function fetchSaleReportResult(jobId: string): Promise<SaleReportRaw> {
  const res = await apiFetch(`/api/v1/sale-report/jobs/${encodeURIComponent(jobId)}/result`, {
    schema: rawEnvelope,
    timeoutMs: RESULT_TIMEOUT_MS,
  });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được kết quả Sale report");
  }
  return res.data;
}

/** GET /api/v1/sale-report/jobs/{id}/export — tải CSV đầy đủ của job. */
export async function exportSaleReportCsv(jobId: string): Promise<DownloadResult> {
  return apiDownload(
    `/api/v1/sale-report/jobs/${encodeURIComponent(jobId)}/export`,
    RESULT_TIMEOUT_MS,
  );
}
