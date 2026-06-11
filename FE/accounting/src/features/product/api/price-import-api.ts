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

/** POST /api/v1/price-imports — upload file CSV giá bán (async) → trả job (PENDING). */
export async function submitPriceImport(
  file: File,
  source: PriceSource = "FACTORY",
): Promise<ImportJob> {
  const formData = new FormData();
  formData.append("file", file);
  formData.append("source", source);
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

/**
 * GET /api/v1/price-imports — lịch sử import phân trang, lọc theo khoảng ngày (yyyy-MM-dd, có thể
 * rỗng). Item không kèm details (lấy lazy qua getPriceImportJob khi expand).
 */
export async function fetchImportHistory(
  page: number,
  size: number,
  from: string,
  to: string,
): Promise<ImportHistoryPage> {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (from) {
    params.set("from", from);
  }
  if (to) {
    params.set("to", to);
  }
  const res = await apiFetch(`/api/v1/price-imports?${params.toString()}`, {
    schema: historyEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được lịch sử import");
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
    throw new ApiError(500, "Phản hồi import tier 6 không có dữ liệu");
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
