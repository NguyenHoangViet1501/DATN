import { ApiError, apiFetch } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import { importJobSchema, type ImportJob } from "../schemas/price-import-schema";
import {
  tier6DiffPreviewSchema,
  type Tier6DiffPreview,
} from "../schemas/tier6-oracle-schema";

const previewEnvelope = apiEnvelope(tier6DiffPreviewSchema);
const jobEnvelope = apiEnvelope(importJobSchema);

/** Phạm vi cập nhật giá tier 6: cả hai đều tùy chọn (để trống = toàn bộ bảng giá). */
export interface Tier6OracleParams {
  shortcode: string;
  tag: string;
}

/**
 * Query bảng giá tier 6 (hơn 20k dòng, có PIVOT) chạy lâu hơn nhiều query master → nới timeout hẳn
 * lên 5 phút, khớp query timeout BE đặt cho statement Oracle.
 */
const PREVIEW_TIMEOUT_MS = 300_000;

/** POST /api/v1/tier6-price-updates/preview — đối chiếu Oracle với giá đang lưu (đồng bộ). */
export async function previewTier6OracleUpdate(
  params: Tier6OracleParams,
): Promise<Tier6DiffPreview> {
  const res = await apiFetch("/api/v1/tier6-price-updates/preview", {
    method: "POST",
    body: params,
    schema: previewEnvelope,
    timeoutMs: PREVIEW_TIMEOUT_MS,
  });
  if (!res.data) {
    throw new ApiError(500, "Không xem trước được bảng giá tier 6 từ Oracle");
  }
  return res.data;
}

/** POST /api/v1/tier6-price-updates — xác nhận: tạo job async (BE query lại Oracle rồi ghi giá). */
export async function submitTier6OracleUpdate(params: Tier6OracleParams): Promise<ImportJob> {
  const res = await apiFetch("/api/v1/tier6-price-updates", {
    method: "POST",
    body: params,
    schema: jobEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Phản hồi tạo job cập nhật giá tier 6 không có dữ liệu");
  }
  return res.data;
}
