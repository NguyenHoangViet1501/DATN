import { ApiError, apiFetch } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import {
  importReconcileSchema,
  type ImportReconcile,
} from "../schemas/reconciliation-schema";

const envelope = apiEnvelope(importReconcileSchema);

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
