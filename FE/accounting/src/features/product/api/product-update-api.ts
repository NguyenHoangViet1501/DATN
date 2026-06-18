import { ApiError, apiFetch } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import {
  productUpdateJobSchema,
  type ProductUpdateJob,
} from "../schemas/product-update-schema";

const jobEnvelope = apiEnvelope(productUpdateJobSchema);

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
