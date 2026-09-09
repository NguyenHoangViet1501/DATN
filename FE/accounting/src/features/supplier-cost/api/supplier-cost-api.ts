import { z } from "zod";
import { ApiError, apiDownload, apiFetch, type DownloadResult } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import {
  costInvoiceSummarySchema,
  type CostInvoiceSummary,
} from "@/features/cost/schemas/cost-import-schema";
import {
  supplierCostJobPageSchema,
  supplierCostJobSchema,
  supplierCostPriceWindowSchema,
  supplierCostRecordPageSchema,
  supplierCostWindowRecalcSchema,
  supplierSupplementBatchSchema,
  supplierSupplementDetailPageSchema,
  workshopApplyResultSchema,
  type SupplierCostJob,
  type SupplierCostJobPage,
  type SupplierCostPriceWindow,
  type SupplierCostRecordPage,
  type SupplierCostWindowRecalc,
  type SupplierReconStatus,
  type SupplierSupplementBatch,
  type SupplierSupplementDetailPage,
  type WorkshopApplyResult,
} from "../schemas/supplier-cost-schema";

const jobEnvelope = apiEnvelope(supplierCostJobSchema);
const jobPageEnvelope = apiEnvelope(supplierCostJobPageSchema);
const recordPageEnvelope = apiEnvelope(supplierCostRecordPageSchema);
const workshopEnvelope = apiEnvelope(workshopApplyResultSchema);
const invoiceListEnvelope = apiEnvelope(z.array(z.string()));
// Cùng shape với tab tổng hợp của Import report (BE trả cùng DTO) → dùng lại đúng schema đó.
const invoiceSummaryEnvelope = apiEnvelope(z.array(costInvoiceSummarySchema));
const supplementListEnvelope = apiEnvelope(z.array(supplierSupplementBatchSchema));
const supplementDetailEnvelope = apiEnvelope(supplierSupplementDetailPageSchema);
const supplementBatchEnvelope = apiEnvelope(supplierSupplementBatchSchema);
const appendEnvelope = apiEnvelope(z.number());
const voidEnvelope = apiEnvelope(z.unknown().nullish());
const priceWindowListEnvelope = apiEnvelope(z.array(supplierCostPriceWindowSchema));
const windowRecalcEnvelope = apiEnvelope(supplierCostWindowRecalcSchema);

const BASE = "/api/v1/supplier-cost-recons";

/** Xuất CSV lấy HẾT dòng khớp bộ lọc nên chậm hơn 1 trang bảng — nới timeout so với mặc định. */
const EXPORT_TIMEOUT_MS = 60_000;

/**
 * POST — nạp Sale report cho 1 lần đối soát giá vốn TỰ TÍNH (async → trả job PENDING). Kèm được
 * luôn file invoice xưởng để ra chênh lệch ngay. Giá của mỗi đơn do BE tra theo payment_date của
 * chính đơn đó (như đối soát doanh thu) — không chọn ngày.
 */
export async function submitSupplierCostRecon(
  file: File,
  workshopFile?: File,
): Promise<SupplierCostJob> {
  const formData = new FormData();
  formData.append("file", file);
  if (workshopFile) {
    formData.append("workshopFile", workshopFile);
  }
  const res = await apiFetch(BASE, { method: "POST", body: formData, schema: jobEnvelope });
  if (!res.data) {
    throw new ApiError(500, "Phản hồi đối soát không có dữ liệu job");
  }
  return res.data;
}

/**
 * GET — lịch sử các lần đối soát giá vốn tự tính.
 *
 * @param completed true = tab đã hoàn thành · false = chưa hoàn thành · undefined = cả hai
 */
export async function fetchSupplierCostJobs(
  page: number,
  size: number,
  from: string,
  to: string,
  q?: string,
  completed?: boolean,
): Promise<SupplierCostJobPage> {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (completed !== undefined) {
    params.set("completed", String(completed));
  }
  if (from) {
    params.set("from", from);
  }
  if (to) {
    params.set("to", to);
  }
  if (q) {
    params.set("q", q);
  }
  const res = await apiFetch(`${BASE}?${params.toString()}`, { schema: jobPageEnvelope });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được lịch sử đối soát giá vốn");
  }
  return res.data;
}

/** GET — trạng thái 1 lần đối soát (poll khi đang chạy). */
export async function getSupplierCostJob(jobId: string): Promise<SupplierCostJob> {
  const res = await apiFetch(`${BASE}/${encodeURIComponent(jobId)}`, { schema: jobEnvelope });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được trạng thái đối soát");
  }
  return res.data;
}

/** Bộ lọc bảng chi tiết — giống bộ lọc của trang đối soát giá vốn cũ. */
export interface SupplierCostRecordFilters {
  status?: SupplierReconStatus | undefined;
  orderId?: string | undefined;
  packageId?: string | undefined;
  invoiceNo?: string | undefined;
  from?: string | undefined;
  to?: string | undefined;
  /**
   * Các giá trị "Chênh lệch tổng" được tick ở dropdown lọc của cột; rỗng/undefined = không lọc.
   * BE lọc theo giá trị đã làm tròn 2 chữ số nên gửi đúng số đang hiện trên bảng.
   */
  totalDiffs?: number[] | undefined;
  /** Các giá trị "Ghi chú" được tick — đúng giá trị BE trả trong {@code all_notes}. */
  notes?: string[] | undefined;
  /**
   * Các NGÀY thanh toán (yyyy-MM-dd) được tick ở dropdown lọc của cột Payment date — khác
   * {@code from}/{@code to} (khoảng ngày), đây là từng ngày rời rạc.
   */
  paymentDates?: string[] | undefined;
  /** Các XƯỞNG (cột Partner) được tick — đúng giá trị BE trả trong {@code all_partners}. */
  partners?: string[] | undefined;
}

/**
 * Đổ bộ lọc vào query string. Giá trị mảng gửi thành NHIỀU tham số cùng tên (BE nhận {@code
 * List<BigDecimal>}); giá trị rỗng/mảng rỗng bỏ qua để URL không có tham số vô nghĩa.
 */
function appendFilters(params: URLSearchParams, filters: SupplierCostRecordFilters): void {
  for (const [key, value] of Object.entries(filters)) {
    if (Array.isArray(value)) {
      for (const item of value) {
        params.append(key, String(item));
      }
    } else if (value) {
      params.set(key, value);
    }
  }
}

/** GET — dòng đối soát của 1 lần chạy + hàng tổng, theo bộ lọc. */
export async function fetchSupplierCostRecords(
  jobId: string,
  page: number,
  size: number,
  filters: SupplierCostRecordFilters = {},
): Promise<SupplierCostRecordPage> {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  appendFilters(params, filters);
  const res = await apiFetch(`${BASE}/${encodeURIComponent(jobId)}/records?${params.toString()}`, {
    schema: recordPageEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được dòng đối soát");
  }
  return res.data;
}

/** PUT — đánh dấu lần đối soát ĐÃ HOÀN THÀNH / đưa lại CHƯA HOÀN THÀNH. */
export async function setSupplierCostCompleted(jobId: string, completed: boolean): Promise<void> {
  const path = completed ? "complete" : "reopen";
  await apiFetch(`${BASE}/${encodeURIComponent(jobId)}/${path}`, {
    method: "PUT",
    schema: voidEnvelope,
  });
}

/**
 * DELETE — xoá MỀM 1 lần đối soát (ẩn khỏi danh sách, giữ dữ liệu đã tính). BE trả 422 nếu lần đối
 * soát đã hoàn thành.
 */
export async function deleteSupplierCostRecon(jobId: string): Promise<void> {
  await apiFetch(`${BASE}/${encodeURIComponent(jobId)}`, { method: "DELETE" });
}

/**
 * GET — tải CSV các dòng đối soát theo CÙNG bộ lọc của bảng (BE xuất hết dòng, không phân trang).
 * Tên file do BE đặt kèm tên lần đối soát (đọc từ Content-Disposition).
 */
export async function exportSupplierCostRecordsCsv(
  jobId: string,
  filters: SupplierCostRecordFilters = {},
): Promise<DownloadResult> {
  const params = new URLSearchParams();
  appendFilters(params, filters);
  const qs = params.toString();
  return apiDownload(
    `${BASE}/${encodeURIComponent(jobId)}/records/export${qs ? `?${qs}` : ""}`,
    EXPORT_TIMEOUT_MS,
  );
}

/** PUT — đổi tên hiển thị của lần đối soát (mặc định là tên file Sale report đã nạp). */
export async function renameSupplierCostRecon(jobId: string, name: string): Promise<void> {
  await apiFetch(`${BASE}/${encodeURIComponent(jobId)}/name`, {
    method: "PUT",
    body: { name },
    schema: voidEnvelope,
  });
}

/** GET — danh sách invoice no. của lần đối soát (nguồn cho dropdown lọc). */
export async function fetchSupplierCostInvoiceNos(jobId: string): Promise<string[]> {
  const res = await apiFetch(`${BASE}/${encodeURIComponent(jobId)}/invoices`, {
    schema: invoiceListEnvelope,
  });
  return res.data ?? [];
}

/**
 * POST — BỔ SUNG Sale report vào lần đối soát: chỉ thêm order/SKU chưa có (tiền vẫn tự tính).
 * Trả số dòng đã thêm.
 */
export async function appendSupplierCostReport(jobId: string, file: File): Promise<number> {
  const formData = new FormData();
  formData.append("file", file);
  const res = await apiFetch(`${BASE}/${encodeURIComponent(jobId)}/report`, {
    method: "POST",
    body: formData,
    schema: appendEnvelope,
  });
  return res.data ?? 0;
}

/** PUT — ghi chú kế toán cho 1 package (rỗng = xoá). */
export async function saveSupplierCostNote(
  jobId: string,
  orderId: string,
  packageId: string,
  note: string,
): Promise<void> {
  await apiFetch(`${BASE}/${encodeURIComponent(jobId)}/note`, {
    method: "PUT",
    body: { order_id: orderId, package_id: packageId, note },
    schema: voidEnvelope,
  });
}

/** POST — áp / bổ sung file invoice xưởng vào lần đối soát đã nạp xong. */
export async function applySupplierCostWorkshopFile(
  jobId: string,
  file: File,
): Promise<WorkshopApplyResult> {
  const formData = new FormData();
  formData.append("file", file);
  const res = await apiFetch(`${BASE}/${encodeURIComponent(jobId)}/workshop`, {
    method: "POST",
    body: formData,
    schema: workshopEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Áp file xưởng không có dữ liệu trả về");
  }
  return res.data;
}

/** GET — thẻ "Tổng hợp invoice" của lần đối soát: mỗi số hoá đơn 1 thẻ tổng tiền THEO XƯỞNG. */
export async function fetchSupplierCostInvoiceSummaries(
  jobId: string,
): Promise<CostInvoiceSummary[]> {
  const res = await apiFetch(`${BASE}/${encodeURIComponent(jobId)}/invoice-summaries`, {
    schema: invoiceSummaryEnvelope,
  });
  return res.data ?? [];
}

/** GET — lịch sử các lần bổ sung của lần đối soát (mới nhất trước). */
export async function fetchSupplierCostSupplements(
  jobId: string,
): Promise<SupplierSupplementBatch[]> {
  const res = await apiFetch(`${BASE}/${encodeURIComponent(jobId)}/supplements`, {
    schema: supplementListEnvelope,
  });
  return res.data ?? [];
}

/** GET — chi tiết các dòng của 1 lần bổ sung (phân trang). */
export async function fetchSupplierCostSupplementDetails(
  jobId: string,
  batchId: string,
  page: number,
  size: number,
): Promise<SupplierSupplementDetailPage> {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  const res = await apiFetch(
    `${BASE}/${encodeURIComponent(jobId)}/supplements/${encodeURIComponent(batchId)}?${params}`,
    { schema: supplementDetailEnvelope },
  );
  if (!res.data) {
    throw new ApiError(500, "Chi tiết lần bổ sung không có dữ liệu trả về");
  }
  return res.data;
}

/** POST — thu hồi 1 lần bổ sung (chỉ lần mới nhất chưa thu hồi). */
export async function revokeSupplierCostSupplement(
  jobId: string,
  batchId: string,
): Promise<SupplierSupplementBatch> {
  const res = await apiFetch(
    `${BASE}/${encodeURIComponent(jobId)}/supplements/${encodeURIComponent(batchId)}/revoke`,
    { method: "POST", schema: supplementBatchEnvelope },
  );
  if (!res.data) {
    throw new ApiError(500, "Thu hồi không có dữ liệu trả về");
  }
  return res.data;
}

/**
 * GET — các ĐỢT bảng giá trả sup dùng được cho nhóm package đã tích. BE trả 422 nếu các package
 * thuộc nhiều xưởng (bảng giá là của từng xưởng).
 */
export async function fetchSupplierCostPriceWindows(
  jobId: string,
  packageIds: string[],
): Promise<SupplierCostPriceWindow[]> {
  const params = new URLSearchParams();
  for (const id of packageIds) {
    params.append("packageIds", id);
  }
  const res = await apiFetch(
    `${BASE}/${encodeURIComponent(jobId)}/price-windows?${params.toString()}`,
    { schema: priceWindowListEnvelope },
  );
  return res.data ?? [];
}

/** POST — đối soát lại các package đã tích theo ĐÚNG đợt giá được chọn. */
export async function recalcSupplierCostWindow(
  jobId: string,
  packageIds: string[],
  applyFrom: string,
): Promise<SupplierCostWindowRecalc> {
  const res = await apiFetch(`${BASE}/${encodeURIComponent(jobId)}/recalc-window`, {
    method: "POST",
    body: { package_ids: packageIds, apply_from: applyFrom },
    schema: windowRecalcEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Đối soát lại không có dữ liệu trả về");
  }
  return res.data;
}
