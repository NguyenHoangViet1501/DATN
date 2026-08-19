import { z } from "zod";
import { ApiError, apiFetch } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import {
  saleReportImportHistoryPageSchema,
  saleReportImportJobSchema,
  saleReportOrderPageSchema,
  type SaleReportImportHistoryPage,
  type SaleReportImportJob,
  type SaleReportOrderPage,
} from "../schemas/sale-report-import-schema";

const jobEnvelope = apiEnvelope(saleReportImportJobSchema);
const historyEnvelope = apiEnvelope(saleReportImportHistoryPageSchema);
const orderPageEnvelope = apiEnvelope(saleReportOrderPageSchema);
const partnersEnvelope = apiEnvelope(z.array(z.string()));

/** POST /api/v1/sale-report-imports — upload CSV report (async) → trả job (PENDING). */
export async function submitSaleReportImport(
  file: File,
  paymentFile?: File | null,
): Promise<SaleReportImportJob> {
  const formData = new FormData();
  formData.append("file", file);
  if (paymentFile) {
    formData.append("paymentFile", paymentFile);
  }
  const res = await apiFetch("/api/v1/sale-report-imports", {
    method: "POST",
    body: formData,
    schema: jobEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Phản hồi import không có dữ liệu job");
  }
  return res.data;
}

/** GET /api/v1/sale-report-imports/{jobId} — trạng thái + kết quả job (poll). */
export async function getSaleReportImportJob(jobId: string): Promise<SaleReportImportJob> {
  const res = await apiFetch(`/api/v1/sale-report-imports/${encodeURIComponent(jobId)}`, {
    schema: jobEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được trạng thái job");
  }
  return res.data;
}

/**
 * GET /api/v1/sale-report-imports — lịch sử import phân trang, lọc theo khoảng ngày (yyyy-MM-dd) và
 * tên report.
 *
 * @param name từ khoá tìm theo tên report (khớp một phần, không phân biệt hoa/thường); rỗng → bỏ qua
 */
export async function fetchSaleReportImports(
  page: number,
  size: number,
  from: string,
  to: string,
  completed: boolean,
  name: string,
): Promise<SaleReportImportHistoryPage> {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size),
    completed: String(completed),
  });
  if (from) {
    params.set("from", from);
  }
  if (to) {
    params.set("to", to);
  }
  if (name.trim()) {
    params.set("name", name.trim());
  }
  const res = await apiFetch(`/api/v1/sale-report-imports?${params.toString()}`, {
    schema: historyEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được lịch sử import");
  }
  return res.data;
}

/** PUT /api/v1/sale-report-imports/{jobId}/complete — đánh dấu đối soát ĐÃ hoàn thành. */
export async function completeSaleReportImport(jobId: string): Promise<void> {
  await apiFetch(`/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/complete`, {
    method: "PUT",
    schema: apiEnvelope(z.unknown()),
  });
}

/** PUT /api/v1/sale-report-imports/{jobId}/reopen — đưa đối soát VỀ chưa hoàn thành. */
export async function reopenSaleReportImport(jobId: string): Promise<void> {
  await apiFetch(`/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/reopen`, {
    method: "PUT",
    schema: apiEnvelope(z.unknown()),
  });
}

/** PUT /api/v1/sale-report-imports/{jobId}/name — đổi tên hiển thị của job. */
export async function renameSaleReportImport(jobId: string, name: string): Promise<void> {
  await apiFetch(`/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/name`, {
    method: "PUT",
    body: { name },
    schema: apiEnvelope(z.unknown()),
  });
}

/**
 * DELETE /api/v1/sale-report-imports/{jobId} — xoá MỀM 1 lần đối soát (ẩn khỏi danh sách, dữ liệu
 * import vẫn giữ ở BE). BE trả 422 nếu đối soát đã hoàn thành.
 */
export async function deleteSaleReportImport(jobId: string): Promise<void> {
  await apiFetch(`/api/v1/sale-report-imports/${encodeURIComponent(jobId)}`, {
    method: "DELETE",
    schema: apiEnvelope(z.unknown()),
  });
}

/**
 * GET /api/v1/sale-report-imports/{jobId}/records — dữ liệu đã lưu, gom theo order (phân trang).
 * Lọc theo partner (partner_name) khi truyền — bỏ trống = mọi partner.
 */
export async function fetchSaleReportOrders(
  jobId: string,
  page: number,
  size: number,
  partner?: string,
  status?: string,
  orderId?: string,
  from?: string,
  to?: string,
  sellerId?: string,
): Promise<SaleReportOrderPage> {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (partner) {
    params.set("partner", partner);
  }
  if (status) {
    params.set("status", status);
  }
  if (orderId) {
    params.set("orderId", orderId);
  }
  if (from) {
    params.set("from", from);
  }
  if (to) {
    params.set("to", to);
  }
  if (sellerId) {
    params.set("sellerId", sellerId);
  }
  const res = await apiFetch(
    `/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/records?${params.toString()}`,
    { schema: orderPageEnvelope },
  );
  if (!res.data) {
    throw new ApiError(500, "Không lấy được dữ liệu import");
  }
  return res.data;
}

/** GET /api/v1/sale-report-imports/{jobId}/partners — danh sách partner (distinct) để đổ dropdown lọc. */
export async function fetchSaleReportPartners(jobId: string): Promise<string[]> {
  const res = await apiFetch(
    `/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/partners`,
    { schema: partnersEnvelope },
  );
  return res.data ?? [];
}
