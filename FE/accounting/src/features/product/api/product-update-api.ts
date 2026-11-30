import { ApiError, apiFetch } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import {
  productUpdateHistoryPageSchema,
  productUpdateJobSchema,
  type ProductUpdateHistoryPage,
  type ProductUpdateJob,
} from "../schemas/product-update-schema";

const jobEnvelope = apiEnvelope(productUpdateJobSchema);
const historyEnvelope = apiEnvelope(productUpdateHistoryPageSchema);

/** POST /api/v1/product-updates — upload file CSV master sản phẩm (async) → trả job (PENDING). */
export async function submitProductUpdate(file: File): Promise<ProductUpdateJob> {
  const formData = new FormData();
  formData.append("file", file);
  const res = await apiFetch("/api/v1/product-updates", {
    method: "POST",
    body: formData,
    schema: jobEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Phản hồi cập nhật sản phẩm không có dữ liệu job");
  }
  return res.data;
}

/**
 * GET /api/v1/product-updates — lịch sử update sản phẩm phân trang, lọc khoảng ngày (yyyy-MM-dd, có
 * thể rỗng). Item không kèm details (lấy lazy qua getProductUpdateJob khi expand).
 */
export async function fetchProductUpdateHistory(
  page: number,
  size: number,
  from: string,
  to: string,
): Promise<ProductUpdateHistoryPage> {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (from) {
    params.set("from", from);
  }
  if (to) {
    params.set("to", to);
  }
  const res = await apiFetch(`/api/v1/product-updates?${params.toString()}`, {
    schema: historyEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được lịch sử cập nhật sản phẩm");
  }
  return res.data;
}

/** GET /api/v1/product-updates/{jobId} — trạng thái + kết quả job (poll). */
export async function getProductUpdateJob(jobId: string): Promise<ProductUpdateJob> {
  const res = await apiFetch(`/api/v1/product-updates/${encodeURIComponent(jobId)}`, {
    schema: jobEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được trạng thái job cập nhật sản phẩm");
  }
  return res.data;
}
