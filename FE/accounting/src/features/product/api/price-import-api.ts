import { ApiError, apiFetch } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import {
  importHistoryPageSchema,
  importJobSchema,
  tier6ImportResultSchema,
  type ImportHistoryPage,
  type ImportJob,
  type Tier6ImportResult,
} from "../schemas/price-import-schema";

const jobEnvelope = apiEnvelope(importJobSchema);
const historyEnvelope = apiEnvelope(importHistoryPageSchema);
const tier6Envelope = apiEnvelope(tier6ImportResultSchema);

/** Loại giá khi import: giá xưởng (mặc định) hoặc giá khuyến mãi (file CTKM). */
export type PriceSource = "FACTORY" | "PROMOTION";

/**
 * POST /api/v1/price-imports — upload file CSV giá bán (async) → trả job (PENDING). Giá xưởng
 * (FACTORY) kèm cửa sổ hiệu lực: {@code applyFrom} (bắt buộc) + {@code applyTo} (tùy chọn), dạng ISO
 * datetime (vd "2026-06-05T00:00"). KM bỏ qua các tham số này.
 */
export async function submitPriceImport(
  file: File,
  source: PriceSource = "FACTORY",
  applyFrom?: string,
  applyTo?: string,
): Promise<ImportJob> {
  const formData = new FormData();
  formData.append("file", file);
  formData.append("source", source);
  if (applyFrom) {
    formData.append("applyFrom", applyFrom);
  }
  if (applyTo) {
    formData.append("applyTo", applyTo);
  }
  const res = await apiFetch("/api/v1/price-imports", {
    method: "POST",
    body: formData,
    schema: jobEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Phản hồi nhập file không có dữ liệu");
  }
  return res.data;
}

/**
 * GET /api/v1/price-imports — lịch sử import phân trang, lọc theo khoảng ngày (yyyy-MM-dd, có thể
 * rỗng). Item không kèm details (lấy lazy qua getPriceImportJob khi expand).
 */
export async function fetchImportHistory(
  page: number,
  size: number,
  from: string,
  to: string,
  q?: string,
): Promise<ImportHistoryPage> {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (from) {
    params.set("from", from);
  }
  if (to) {
    params.set("to", to);
  }
  // Tìm theo TÊN FILE đã import (chứa chuỗi, không phân biệt hoa thường).
  if (q) {
    params.set("q", q);
  }
  const res = await apiFetch(`/api/v1/price-imports?${params.toString()}`, {
    schema: historyEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được lịch sử nhập giá");
  }
  return res.data;
}

/**
 * POST /api/v1/price-imports/tier6 — upload file giá tier 6 (cột S_SKU + TIER_6_PRICE). ĐỒNG BỘ:
 * trả thống kê ngay (chỉ nạp bậc TIER_6, nguồn FACTORY).
 */
export async function submitTier6Import(file: File): Promise<Tier6ImportResult> {
  const formData = new FormData();
  formData.append("file", file);
  const res = await apiFetch("/api/v1/price-imports/tier6", {
    method: "POST",
    body: formData,
    schema: tier6Envelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Phản hồi nhập giá Tier 6 không có dữ liệu");
  }
  return res.data;
}

/**
 * POST /api/v1/price-imports/{jobId}/revoke — thu hồi 1 lần import giá XƯỞNG (soft-delete toàn bộ
 * giá của batch). Trả job đã cập nhật (revokedAt set). Chỉ áp dụng job FACTORY.
 */
export async function revokeImportJob(jobId: string): Promise<ImportJob> {
  const res = await apiFetch(`/api/v1/price-imports/${encodeURIComponent(jobId)}/revoke`, {
    method: "POST",
    schema: jobEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Thu hồi lượt nhập không có dữ liệu");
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
