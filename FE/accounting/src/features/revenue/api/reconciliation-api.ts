import { ApiError, apiDownload, apiFetch } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import {
  importReconcileSchema,
  lineReconListSchema,
  orderReconResultsPageSchema,
  type ImportReconcile,
  type LineReconList,
  type OrderReconResultsPage,
} from "../schemas/reconciliation-schema";

const envelope = apiEnvelope(importReconcileSchema);
const resultsEnvelope = apiEnvelope(orderReconResultsPageSchema);
const lineResultsEnvelope = apiEnvelope(lineReconListSchema);

/** POST /api/v1/sale-report-imports/reconcile — upload CSV → import ĐỒNG BỘ + đối soát luôn. */
export async function importAndReconcile(file: File, size = 100): Promise<ImportReconcile> {
  const formData = new FormData();
  formData.append("file", file);
  const res = await apiFetch(`/api/v1/sale-report-imports/reconcile?page=0&size=${size}`, {
    method: "POST",
    body: formData,
    schema: envelope,
    timeoutMs: 60_000, // import đồng bộ có thể lâu hơn 10s mặc định
  });
  if (!res.data) {
    throw new ApiError(500, "Phản hồi đối soát không có dữ liệu");
  }
  return res.data;
}

/**
 * GET /api/v1/sale-report-imports/{jobId}/reconciliation-results — kết quả đối soát ĐÃ LƯU
 * (snapshot order-level) của 1 job, sắp theo order_id (khớp /records để ghép theo trang).
 */
export async function fetchReconciliationResults(
  jobId: string,
  page: number,
  size: number,
  partner?: string,
  status?: string,
): Promise<OrderReconResultsPage> {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (partner) {
    params.set("partner", partner);
  }
  if (status) {
    params.set("status", status);
  }
  const res = await apiFetch(
    `/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/reconciliation-results?${params.toString()}`,
    { schema: resultsEnvelope },
  );
  if (!res.data) {
    throw new ApiError(500, "Không lấy được kết quả đối soát đã lưu");
  }
  return res.data;
}

/**
 * GET /api/v1/sale-report-imports/{jobId}/reconciliation-line-results — kết quả đối soát PER-LINE đã
 * lưu cho các order ở trang (page,size). FE ghép theo (order, package, seq, sku).
 */
export async function fetchReconciliationLineResults(
  jobId: string,
  page: number,
  size: number,
  partner?: string,
  status?: string,
): Promise<LineReconList> {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (partner) {
    params.set("partner", partner);
  }
  if (status) {
    params.set("status", status);
  }
  const res = await apiFetch(
    `/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/reconciliation-line-results?${params.toString()}`,
    { schema: lineResultsEnvelope },
  );
  return res.data ?? [];
}

/**
 * GET /api/v1/sale-report-imports/{jobId}/reconciliation-results/export — tải CSV kết quả đối soát.
 * mismatchOnly = true → chỉ đơn chưa khớp. partner để lọc theo partner đang xem.
 */
export async function exportReconciliationResultsCsv(
  jobId: string,
  opts: { mismatchOnly?: boolean; partner?: string } = {},
): Promise<Blob> {
  const params = new URLSearchParams();
  if (opts.mismatchOnly) {
    params.set("mismatchOnly", "true");
  }
  if (opts.partner) {
    params.set("partner", opts.partner);
  }
  const qs = params.toString();
  return apiDownload(
    `/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/reconciliation-results/export${
      qs ? `?${qs}` : ""
    }`,
  );
}
