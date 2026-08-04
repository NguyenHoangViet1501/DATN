import { z } from "zod";
import { ApiError, apiFetch } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import { productUpdateJobSchema, type ProductUpdateJob } from "../schemas/product-update-schema";
import {
  oracleProductPreviewSchema,
  type OracleProductPreview,
} from "../schemas/product-oracle-schema";

const previewEnvelope = apiEnvelope(oracleProductPreviewSchema);
const jobEnvelope = apiEnvelope(productUpdateJobSchema);
const tagsEnvelope = apiEnvelope(z.array(z.string()));

/** Tham số "Tự động cập nhật": tag xưởng (bắt buộc) + shortcode (tùy chọn, để trống = cả tag). */
export interface OracleUpdateParams {
  shortcode: string;
  tag: string;
}

/** GET /api/v1/product-updates/oracle/tags — danh sách tag (xưởng) lấy từ Oracle. */
export async function fetchOracleTags(): Promise<string[]> {
  const res = await apiFetch("/api/v1/product-updates/oracle/tags", {
    schema: tagsEnvelope,
    // Query Oracle (distinct tag) — dữ liệu ít nhưng vẫn nới timeout phòng server bận.
    timeoutMs: 20_000,
  });
  return res.data ?? [];
}

/** POST /api/v1/product-updates/oracle/preview — query Oracle xem trước (đồng bộ). */
export async function previewOracleProductUpdate(
  params: OracleUpdateParams,
): Promise<OracleProductPreview> {
  const res = await apiFetch("/api/v1/product-updates/oracle/preview", {
    method: "POST",
    body: params,
    schema: previewEnvelope,
    // Query Oracle join vài bảng → nới timeout hơn mặc định 10s.
    timeoutMs: 20_000,
  });
  if (!res.data) {
    throw new ApiError(500, "Không xem trước được dữ liệu Oracle");
  }
  return res.data;
}

/** POST /api/v1/product-updates/oracle — xác nhận: tạo job async (BE query lại Oracle). */
export async function submitOracleProductUpdate(
  params: OracleUpdateParams,
): Promise<ProductUpdateJob> {
  const res = await apiFetch("/api/v1/product-updates/oracle", {
    method: "POST",
    body: params,
    schema: jobEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Phản hồi tạo job tự động cập nhật không có dữ liệu");
  }
  return res.data;
}
