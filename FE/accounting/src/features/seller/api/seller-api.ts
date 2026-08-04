import { ApiError, apiFetch } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import {
  sellerTierPageSchema,
  sellerImportResultSchema,
  oracleSellerTierPreviewSchema,
  type SellerTierPage,
  type SellerImportResult,
  type OracleSellerTierPreview,
} from "../schemas/seller-schema";

const envelope = apiEnvelope(sellerTierPageSchema);
const importEnvelope = apiEnvelope(sellerImportResultSchema);
const oraclePreviewEnvelope = apiEnvelope(oracleSellerTierPreviewSchema);

/**
 * GET /api/v1/sellers — danh sách kỳ tier seller phân trang, lọc theo seller_id/tên/email +
 * tier (null = mọi bậc).
 */
export async function fetchSellers(
  page: number,
  size: number,
  q: string,
  tier: number | null,
  month: string,
): Promise<SellerTierPage> {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (q) {
    params.set("q", q);
  }
  if (tier !== null) {
    params.set("tier", String(tier));
  }
  if (month) {
    params.set("month", month);
  }
  const res = await apiFetch(`/api/v1/sellers?${params.toString()}`, { schema: envelope });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được danh sách seller");
  }
  return res.data;
}

/**
 * POST /api/v1/sellers/import — upload file CSV tier seller (user_tier.csv). ĐỒNG BỘ.
 */
export async function submitSellerTierImport(file: File): Promise<SellerImportResult> {
  const formData = new FormData();
  formData.append("file", file);
  const res = await apiFetch("/api/v1/sellers/import", {
    method: "POST",
    body: formData,
    schema: importEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Phản hồi import không có dữ liệu kết quả");
  }
  return res.data;
}

/** POST /api/v1/sellers/oracle/preview — query Oracle tier seller để xem trước (đồng bộ). */
export async function previewOracleSellerTiers(): Promise<OracleSellerTierPreview> {
  const res = await apiFetch("/api/v1/sellers/oracle/preview", {
    method: "POST",
    schema: oraclePreviewEnvelope,
    // Query Oracle join 2 bảng, nhiều dòng → nới timeout hơn mặc định 10s.
    timeoutMs: 20_000,
  });
  if (!res.data) {
    throw new ApiError(500, "Không xem trước được dữ liệu tier từ Oracle");
  }
  return res.data;
}

/** DELETE /api/v1/sellers/{id} — xoá mềm 1 kỳ tier seller (ẩn khỏi danh sách + đối soát). */
export async function deleteSellerTier(id: number): Promise<void> {
  await apiFetch(`/api/v1/sellers/${id}`, { method: "DELETE" });
}

/** POST /api/v1/sellers/oracle — cập nhật tier seller lấy trực tiếp từ Oracle (đồng bộ). */
export async function importOracleSellerTiers(): Promise<SellerImportResult> {
  const res = await apiFetch("/api/v1/sellers/oracle", {
    method: "POST",
    schema: importEnvelope,
    timeoutMs: 30_000,
  });
  if (!res.data) {
    throw new ApiError(500, "Phản hồi cập nhật tier từ Oracle không có dữ liệu");
  }
  return res.data;
}

