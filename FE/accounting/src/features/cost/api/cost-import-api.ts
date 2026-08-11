import { z } from "zod";
import { ApiError, apiDownload, apiFetch, type DownloadResult } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import {
  costImportHistoryPageSchema,
  costImportJobSchema,
  costInvoiceFillResultSchema,
  costInvoiceSummarySchema,
  costRecordPageSchema,
  costSupplementBatchSchema,
  costSupplementDetailPageSchema,
  workshopApplyResultSchema,
  type CostImportHistoryPage,
  type CostImportJob,
  type CostImportKind,
  type CostInvoiceFillResult,
  type CostInvoiceSummary,
  type CostRecordPage,
  type CostSupplementBatch,
  type CostSupplementDetailPage,
  type WorkshopApplyResult,
} from "../schemas/cost-import-schema";

const jobEnvelope = apiEnvelope(costImportJobSchema);
const historyEnvelope = apiEnvelope(costImportHistoryPageSchema);
const recordPageEnvelope = apiEnvelope(costRecordPageSchema);
const invoicesEnvelope = apiEnvelope(z.array(z.string()));
const invoiceSummaryEnvelope = apiEnvelope(z.array(costInvoiceSummarySchema));
const supplementListEnvelope = apiEnvelope(z.array(costSupplementBatchSchema));
const supplementDetailEnvelope = apiEnvelope(costSupplementDetailPageSchema);
const supplementBatchEnvelope = apiEnvelope(costSupplementBatchSchema);

/** Kết quả bổ sung report vào job đã có (chỉ cần số dòng để báo cho người dùng). */
const appendResultSchema = z
  .object({ rows_total: z.number(), rows_imported: z.number(), rows_skipped: z.number() })
  .transform((r) => ({
    rowsTotal: r.rows_total,
    rowsImported: r.rows_imported,
    rowsSkipped: r.rows_skipped,
  }));
export type CostAppendResult = z.infer<typeof appendResultSchema>;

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

/**
 * POST /api/v1/cost-report-imports/{jobId}/append-report — bổ sung thêm file Sale report vào job đã
 * có: dòng chưa có thì thêm, đã có thì cập nhật số mới. Trả số dòng bổ sung.
 */
export async function appendCostReport(jobId: string, file: File): Promise<CostAppendResult> {
  const formData = new FormData();
  formData.append("file", file);
  const res = await apiFetch(
    `/api/v1/cost-report-imports/${encodeURIComponent(jobId)}/append-report`,
    { method: "POST", body: formData, schema: apiEnvelope(appendResultSchema), timeoutMs: 120_000 },
  );
  if (!res.data) {
    throw new ApiError(500, "Phản hồi bổ sung report không có dữ liệu");
  }
  return res.data;
}

/**
 * PUT /api/v1/cost-report-imports/{jobId}/records/note — lưu ghi chú cho 1 package (order +
 * package).
 */
export async function saveCostNote(
  jobId: string,
  orderId: string,
  packageId: string,
  note: string,
): Promise<void> {
  await apiFetch(`/api/v1/cost-report-imports/${encodeURIComponent(jobId)}/records/note`, {
    method: "PUT",
    body: { order_id: orderId, package_id: packageId, note },
  });
}

/**
 * DELETE /api/v1/cost-report-imports/{jobId} — xoá MỀM 1 lần đối soát (ẩn khỏi danh sách, dữ liệu
 * import vẫn giữ ở BE). BE trả 422 nếu đối soát đã hoàn thành.
 */
export async function deleteCostReportImport(jobId: string): Promise<void> {
  await apiFetch(`/api/v1/cost-report-imports/${encodeURIComponent(jobId)}`, {
    method: "DELETE",
  });
}

/** PUT /api/v1/cost-report-imports/{jobId}/name — đổi tên hiển thị của job. */
export async function renameCostReportImport(jobId: string, name: string): Promise<void> {
  await apiFetch(`/api/v1/cost-report-imports/${encodeURIComponent(jobId)}/name`, {
    method: "PUT",
    body: { name },
  });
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

/**
 * GET /api/v1/cost-report-imports — lịch sử import phân trang, lọc theo khoảng ngày (yyyy-MM-dd),
 * trạng thái hoàn thành (completed=true → tab đã hoàn thành) và tên report.
 *
 * @param completed null → lấy cả đã và chưa hoàn thành (tab invoice theo tháng)
 * @param name từ khoá tìm theo tên report (khớp một phần, không phân biệt hoa/thường); rỗng → bỏ qua
 * @param kind loại kỳ cần lấy; mặc định COST_RECON (2 tab đối soát giá vốn)
 */
export async function fetchCostReportImports(
  page: number,
  size: number,
  from: string,
  to: string,
  completed: boolean | null,
  name: string,
  kind: CostImportKind = "COST_RECON",
): Promise<CostImportHistoryPage> {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size),
    kind,
  });
  if (completed !== null) {
    params.set("completed", String(completed));
  }
  if (from) {
    params.set("from", from);
  }
  if (to) {
    params.set("to", to);
  }
  if (name.trim()) {
    params.set("name", name.trim());
  }
  const res = await apiFetch(`/api/v1/cost-report-imports?${params.toString()}`, {
    schema: historyEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được lịch sử import");
  }
  return res.data;
}

/** PUT /api/v1/cost-report-imports/{jobId}/complete — đánh dấu đối soát ĐÃ hoàn thành. */
export async function completeCostReportImport(jobId: string): Promise<void> {
  await apiFetch(`/api/v1/cost-report-imports/${encodeURIComponent(jobId)}/complete`, {
    method: "PUT",
  });
}

/** PUT /api/v1/cost-report-imports/{jobId}/reopen — đưa đối soát VỀ chưa hoàn thành. */
export async function reopenCostReportImport(jobId: string): Promise<void> {
  await apiFetch(`/api/v1/cost-report-imports/${encodeURIComponent(jobId)}/reopen`, {
    method: "PUT",
  });
}

/**
 * GET /api/v1/cost-report-imports/{jobId}/records — dữ liệu giá vốn đã lưu (phân trang phẳng). Lọc
 * theo orderId, trạng thái đối soát (MATCHED/MISMATCH/NO_INFO), và khoảng payment_date (yyyy-MM-dd).
 */
export async function fetchCostRecords(
  jobId: string,
  page: number,
  size: number,
  filters?: {
    orderId?: string | undefined;
    packageId?: string | undefined;
    status?: string | undefined;
    invoiceNo?: string | undefined;
    from?: string | undefined;
    to?: string | undefined;
    notes?: string[] | undefined;
  },
): Promise<CostRecordPage> {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (filters?.orderId) {
    params.set("orderId", filters.orderId);
  }
  if (filters?.packageId) {
    params.set("packageId", filters.packageId);
  }
  if (filters?.status) {
    params.set("status", filters.status);
  }
  if (filters?.invoiceNo) {
    params.set("invoiceNo", filters.invoiceNo);
  }
  if (filters?.from) {
    params.set("from", filters.from);
  }
  if (filters?.to) {
    params.set("to", filters.to);
  }
  // Lọc theo ghi chú là DANH SÁCH giá trị được tick → lặp param, ô "chưa ghi chú" là chuỗi rỗng.
  for (const note of filters?.notes ?? []) {
    params.append("notes", note);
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


/**
 * POST /api/v1/cost-report-imports/monthly-invoice — import INVOICE THEO THÁNG (async): cùng file
 * report như đối soát giá vốn, BE chỉ giữ đơn có ngày duyệt (D_ACCEPTED) trong `month` (yyyy-MM).
 */
export async function submitMonthlyInvoiceImport(
  file: File,
  month: string,
): Promise<CostImportJob> {
  const formData = new FormData();
  formData.append("file", file);
  formData.append("month", month);
  const res = await apiFetch("/api/v1/cost-report-imports/monthly-invoice", {
    method: "POST",
    body: formData,
    schema: jobEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Phản hồi import không có dữ liệu job");
  }
  return res.data;
}

/**
 * POST /api/v1/cost-report-imports/{jobId}/fill-invoices — điền hoá đơn + số xưởng cho kỳ invoice
 * theo tháng, lấy từ các lần đối soát giá vốn ĐÃ HOÀN THÀNH có payment date trong tháng của kỳ.
 */
export async function fillCostInvoices(jobId: string): Promise<CostInvoiceFillResult> {
  const res = await apiFetch(
    `/api/v1/cost-report-imports/${encodeURIComponent(jobId)}/fill-invoices`,
    { method: "POST", schema: apiEnvelope(costInvoiceFillResultSchema), timeoutMs: 300_000 },
  );
  if (!res.data) {
    throw new ApiError(500, "Phản hồi fill hoá đơn không có dữ liệu");
  }
  return res.data;
}

/** GET /api/v1/cost-report-imports/{jobId}/records/invoices — danh sách invoice_no distinct (dropdown lọc). */
export async function fetchCostInvoices(jobId: string): Promise<string[]> {
  const res = await apiFetch(
    `/api/v1/cost-report-imports/${encodeURIComponent(jobId)}/records/invoices`,
    { schema: invoicesEnvelope },
  );
  return res.data ?? [];
}

/**
 * GET /api/v1/cost-report-imports/{jobId}/records/invoice-summary — tab "Tổng hợp invoice": mỗi số
 * hoá đơn của kỳ là 1 thẻ tổng tiền theo xưởng (đã trừ refund).
 */
export async function fetchCostInvoiceSummaries(jobId: string): Promise<CostInvoiceSummary[]> {
  const res = await apiFetch(
    `/api/v1/cost-report-imports/${encodeURIComponent(jobId)}/records/invoice-summary`,
    { schema: invoiceSummaryEnvelope },
  );
  return res.data ?? [];
}

/**
 * GET /api/v1/cost-report-imports/{jobId}/records/export — tải CSV dữ liệu giá vốn (1 dòng/package)
 * theo bộ lọc. status=MISMATCH → chỉ package lệch.
 */
export async function exportCostRecordsCsv(
  jobId: string,
  filters?: {
    orderId?: string | undefined;
    packageId?: string | undefined;
    status?: string | undefined;
    invoiceNo?: string | undefined;
    from?: string | undefined;
    to?: string | undefined;
    notes?: string[] | undefined;
  },
): Promise<DownloadResult> {
  const params = new URLSearchParams();
  if (filters?.orderId) {
    params.set("orderId", filters.orderId);
  }
  if (filters?.packageId) {
    params.set("packageId", filters.packageId);
  }
  if (filters?.status) {
    params.set("status", filters.status);
  }
  if (filters?.invoiceNo) {
    params.set("invoiceNo", filters.invoiceNo);
  }
  if (filters?.from) {
    params.set("from", filters.from);
  }
  if (filters?.to) {
    params.set("to", filters.to);
  }
  for (const note of filters?.notes ?? []) {
    params.append("notes", note);
  }
  const qs = params.toString();
  return apiDownload(
    `/api/v1/cost-report-imports/${encodeURIComponent(jobId)}/records/export${qs ? `?${qs}` : ""}`,
  );
}

/** GET .../{jobId}/supplements — các lần import bổ sung của kỳ, mới nhất trước. */
export async function fetchCostSupplements(jobId: string): Promise<CostSupplementBatch[]> {
  const res = await apiFetch(
    `/api/v1/cost-report-imports/${encodeURIComponent(jobId)}/supplements`,
    { schema: supplementListEnvelope },
  );
  return res.data ?? [];
}

/** GET .../supplements/{batchId}/details — các dòng đổi giá của 1 lần bổ sung (phân trang). */
export async function fetchCostSupplementDetails(
  jobId: string,
  batchId: string,
  page: number,
  size: number,
): Promise<CostSupplementDetailPage> {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  const res = await apiFetch(
    `/api/v1/cost-report-imports/${encodeURIComponent(jobId)}/supplements/${encodeURIComponent(
      batchId,
    )}/details?${params.toString()}`,
    { schema: supplementDetailEnvelope },
  );
  if (!res.data) {
    throw new ApiError(500, "Không lấy được chi tiết lần bổ sung");
  }
  return res.data;
}

/** POST .../supplements/{batchId}/revoke — thu hồi 1 lần bổ sung, trả giá về như trước lần đó. */
export async function revokeCostSupplement(
  jobId: string,
  batchId: string,
): Promise<CostSupplementBatch> {
  const res = await apiFetch(
    `/api/v1/cost-report-imports/${encodeURIComponent(jobId)}/supplements/${encodeURIComponent(
      batchId,
    )}/revoke`,
    { method: "POST", schema: supplementBatchEnvelope },
  );
  if (!res.data) {
    throw new ApiError(500, "Không thu hồi được lần bổ sung");
  }
  return res.data;
}
