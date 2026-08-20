import { ApiError, apiFetch } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import {
  supplierCatalogPageSchema,
  supplierRowListSchema,
  type SupplierCatalogPage,
  type SupplierPriceRow,
} from "../schemas/supplier-catalog-schema";
import {
  supplierImportHistoryPageSchema,
  supplierImportJobSchema,
  type SupplierImportHistoryPage,
  type SupplierImportJob,
} from "../schemas/supplier-import-schema";

const jobEnvelope = apiEnvelope(supplierImportJobSchema);
const historyEnvelope = apiEnvelope(supplierImportHistoryPageSchema);
const catalogEnvelope = apiEnvelope(supplierCatalogPageSchema);
const rowListEnvelope = apiEnvelope(supplierRowListSchema);

const BASE = "/api/v1/supplier-prices/imports";

/**
 * POST /api/v1/supplier-prices/imports — upload file CSV "Bảng giá Dev Vận hành" (async) → job
 * PENDING. Cửa sổ hiệu lực: applyFrom bắt buộc, applyTo tùy chọn (ISO "2026-06-05T00:00").
 */
export async function submitSupplierPriceImport(
  file: File,
  applyFrom: string,
  applyTo?: string,
): Promise<SupplierImportJob> {
  const formData = new FormData();
  formData.append("file", file);
  formData.append("applyFrom", applyFrom);
  if (applyTo) {
    formData.append("applyTo", applyTo);
  }
  const res = await apiFetch(BASE, { method: "POST", body: formData, schema: jobEnvelope });
  if (!res.data) {
    throw new ApiError(500, "Phản hồi import không có dữ liệu job");
  }
  return res.data;
}

/** GET /api/v1/supplier-prices/imports — lịch sử phân trang, lọc ngày (yyyy-MM-dd) + tên file. */
export async function fetchSupplierImportHistory(
  page: number,
  size: number,
  from: string,
  to: string,
  q?: string,
): Promise<SupplierImportHistoryPage> {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (from) {
    params.set("from", from);
  }
  if (to) {
    params.set("to", to);
  }
  if (q) {
    params.set("q", q);
  }
  const res = await apiFetch(`${BASE}?${params.toString()}`, { schema: historyEnvelope });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được lịch sử import giá trả sup");
  }
  return res.data;
}

/** GET /api/v1/supplier-prices/imports/{jobId} — trạng thái + kết quả job (poll). */
export async function getSupplierImportJob(jobId: string): Promise<SupplierImportJob> {
  const res = await apiFetch(`${BASE}/${encodeURIComponent(jobId)}`, { schema: jobEnvelope });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được trạng thái job");
  }
  return res.data;
}

/**
 * POST /api/v1/supplier-prices/imports/{jobId}/revoke — thu hồi 1 lần import (soft-delete toàn bộ
 * giá của batch). Trả job đã cập nhật (revokedAt set).
 */
export async function revokeSupplierImportJob(jobId: string): Promise<SupplierImportJob> {
  const res = await apiFetch(`${BASE}/${encodeURIComponent(jobId)}/revoke`, {
    method: "POST",
    schema: jobEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Thu hồi import không có dữ liệu job");
  }
  return res.data;
}

/**
 * GET /api/v1/supplier-prices — bảng giá trả sup theo trang (chỉ sản phẩm đang có giá trả sup).
 * {@code date} (yyyy-MM-dd, rỗng = hôm nay) chọn ĐỢT giá muốn xem.
 */
export async function fetchSupplierCatalog(
  page: number,
  size: number,
  q: string,
  tag: string,
  date: string,
): Promise<SupplierCatalogPage> {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (q) {
    params.set("q", q);
  }
  if (tag) {
    params.set("tag", tag);
  }
  if (date) {
    params.set("date", date);
  }
  const res = await apiFetch(`/api/v1/supplier-prices?${params.toString()}`, {
    schema: catalogEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được bảng giá trả sup");
  }
  return res.data;
}

/** GET /api/v1/supplier-prices/{shortcode}/variants — các SKU (màu) của 1 dòng size × xưởng. */
export async function fetchSupplierRowVariants(
  shortcode: string,
  size: string,
  locationId: string,
  date: string,
): Promise<SupplierPriceRow[]> {
  const params = new URLSearchParams({ size, locationId });
  if (date) {
    params.set("date", date);
  }
  const res = await apiFetch(
    `/api/v1/supplier-prices/${encodeURIComponent(shortcode)}/variants?${params.toString()}`,
    { schema: rowListEnvelope },
  );
  return res.data ?? [];
}
