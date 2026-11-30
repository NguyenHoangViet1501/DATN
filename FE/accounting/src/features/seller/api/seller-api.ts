import { ApiError, apiFetch } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import {
  sellerTierPageSchema,
  sellerImportResultSchema,
  type SellerTierPage,
  type SellerImportResult,
} from "../schemas/seller-schema";

const envelope = apiEnvelope(sellerTierPageSchema);
const importEnvelope = apiEnvelope(sellerImportResultSchema);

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
    throw new ApiError(500, "Phản hồi nhập file không có dữ liệu kết quả");
  }
  return res.data;
}

/** DELETE /api/v1/sellers/{id} — xoá mềm 1 kỳ tier seller (ẩn khỏi danh sách + đối soát). */
export async function deleteSellerTier(id: number): Promise<void> {
  await apiFetch(`/api/v1/sellers/${id}`, { method: "DELETE" });
}
