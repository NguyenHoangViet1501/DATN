import { ApiError, apiFetch } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import {
  euTaxRateListSchema,
  usTaxRateListSchema,
  vatExemptPreviewSchema,
  vatExemptSellerListSchema,
  vatExemptSellerSchema,
  vatExemptSyncResultSchema,
  type CreateVatExemptSellerInput,
  type EuTaxRate,
  type UsTaxRate,
  type VatExemptPreview,
  type VatExemptSeller,
  type VatExemptSyncResult,
} from "../schemas/tax-schema";

const euEnvelope = apiEnvelope(euTaxRateListSchema);
const usEnvelope = apiEnvelope(usTaxRateListSchema);
const vatExemptEnvelope = apiEnvelope(vatExemptSellerListSchema);
const vatExemptSyncEnvelope = apiEnvelope(vatExemptSyncResultSchema);
const vatExemptPreviewEnvelope = apiEnvelope(vatExemptPreviewSchema);
const vatExemptSellerEnvelope = apiEnvelope(vatExemptSellerSchema);

const VAT_EXEMPT_BASE = "/api/v1/tax/vat-exempt-sellers";

/** GET /api/v1/tax/eu/rates — bảng thuế suất EU (IOSS). */
export async function fetchEuTaxRates(): Promise<EuTaxRate[]> {
  const res = await apiFetch("/api/v1/tax/eu/rates", { schema: euEnvelope });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được thuế suất EU");
  }
  return res.data;
}

/** GET /api/v1/tax/us/rates — bảng thuế suất US theo bang. */
export async function fetchUsTaxRates(): Promise<UsTaxRate[]> {
  const res = await apiFetch("/api/v1/tax/us/rates", { schema: usEnvelope });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được thuế suất US");
  }
  return res.data;
}

/** GET /api/v1/tax/vat-exempt-sellers — danh sách seller miễn VAT đang approved. */
export async function fetchVatExemptSellers(): Promise<VatExemptSeller[]> {
  const res = await apiFetch(VAT_EXEMPT_BASE, { schema: vatExemptEnvelope });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được danh sách seller miễn VAT");
  }
  return res.data;
}

/** POST /oracle/preview — xem trước đồng bộ Oracle (không đổi dữ liệu). */
export async function previewVatExemptOracle(): Promise<VatExemptPreview> {
  const res = await apiFetch(`${VAT_EXEMPT_BASE}/oracle/preview`, {
    method: "POST",
    schema: vatExemptPreviewEnvelope,
    // Query Oracle read-only → nới timeout hơn mặc định 10s.
    timeoutMs: 20_000,
  });
  if (!res.data) {
    throw new ApiError(500, "Không xem trước được dữ liệu Oracle");
  }
  return res.data;
}

/** POST /oracle — xác nhận đồng bộ từ Oracle (reconcile approved/deleted), trả thống kê. */
export async function syncVatExemptSellersFromOracle(): Promise<VatExemptSyncResult> {
  const res = await apiFetch(`${VAT_EXEMPT_BASE}/oracle`, {
    method: "POST",
    schema: vatExemptSyncEnvelope,
    timeoutMs: 20_000,
  });
  if (!res.data) {
    throw new ApiError(500, "Không đồng bộ được seller miễn VAT từ Oracle");
  }
  return res.data;
}

/** POST / — thêm seller miễn VAT thủ công (chỉ bắt buộc user_id). */
export async function createVatExemptSeller(
  input: CreateVatExemptSellerInput,
): Promise<VatExemptSeller> {
  const res = await apiFetch(VAT_EXEMPT_BASE, {
    method: "POST",
    body: input,
    schema: vatExemptSellerEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Không thêm được seller miễn VAT");
  }
  return res.data;
}

/** DELETE /{id} — xoá mềm 1 seller (chuyển state 'deleted'). */
export async function softDeleteVatExemptSeller(id: string): Promise<void> {
  await apiFetch(`${VAT_EXEMPT_BASE}/${encodeURIComponent(id)}`, {
    method: "DELETE",
    schema: vatExemptSellerEnvelope,
  });
}

import {
  importTaxCatalogPageSchema,
  importTaxJobPageSchema,
  importTaxJobSchema,
  importTaxRowListSchema,
  importTaxSummarySchema,
  type ImportTaxCatalogPage,
  type ImportTaxJob,
  type ImportTaxJobPage,
  type ImportTaxRow,
  type ImportTaxSummary,
} from "../schemas/tax-schema";

const IMPORT_TAX_BASE = "/api/v1/tax/import-taxes";
const importTaxCatalogPageEnvelope = apiEnvelope(importTaxCatalogPageSchema);
const importTaxRowListEnvelope = apiEnvelope(importTaxRowListSchema);
const importTaxSummaryEnvelope = apiEnvelope(importTaxSummarySchema);
const importTaxJobEnvelope = apiEnvelope(importTaxJobSchema);
const importTaxJobPageEnvelope = apiEnvelope(importTaxJobPageSchema);

/** GET /api/v1/tax/import-taxes — Lấy danh sách thuế nhập khẩu phân trang (nhóm theo product). */
export async function fetchImportTaxes(
  page: number,
  size: number,
  q?: string,
  tag?: string,
  calcType: string = "quantity",
  at?: string,
): Promise<ImportTaxCatalogPage> {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size),
    calcType,
  });
  if (q) params.set("q", q);
  if (tag) params.set("tag", tag);
  // Thuế có hiệu lực theo ngày → luôn xem theo 1 mốc; bỏ trống thì BE lấy hôm nay.
  if (at) params.set("at", at);

  const res = await apiFetch(`${IMPORT_TAX_BASE}?${params.toString()}`, {
    schema: importTaxCatalogPageEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được danh sách thuế nhập khẩu");
  }
  return res.data;
}

/** GET /api/v1/tax/import-taxes/{shortcode}/variants — SKU của đúng 1 dòng. */
export async function fetchImportTaxVariants(
  shortcode: string,
  size: string,
  locationId: string,
  calcType: string = "quantity",
  at?: string,
): Promise<ImportTaxRow[]> {
  const params = new URLSearchParams({
    size,
    locationId,
    calcType,
  });
  if (at) params.set("at", at);
  const res = await apiFetch(`${IMPORT_TAX_BASE}/${shortcode}/variants?${params.toString()}`, {
    schema: importTaxRowListEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được danh sách SKU thuế");
  }
  return res.data;
}

/**
 * POST /api/v1/tax/import-taxes/import — Tải file CSV thuế nhập khẩu lên cho 1 cửa sổ hiệu lực.
 * {@code applyFrom} bắt buộc (yyyy-MM-dd), {@code applyTo} bỏ trống = cửa sổ mở.
 */
export async function importImportTaxCsv(
  file: File,
  calcType: string,
  applyFrom: string,
  applyTo?: string,
): Promise<ImportTaxSummary> {
  const formData = new FormData();
  formData.append("file", file);

  const params = new URLSearchParams({ calcType, applyFrom });
  if (applyTo) params.set("applyTo", applyTo);

  const res = await apiFetch(`${IMPORT_TAX_BASE}/import?${params.toString()}`, {
    method: "POST",
    body: formData,
    schema: importTaxSummaryEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Không import được file thuế nhập khẩu");
  }
  return res.data;
}

/** DELETE /api/v1/tax/import-taxes/{id} — Xoá cấu hình thuế nhập khẩu. */
export async function deleteImportTax(id: number): Promise<void> {
  await apiFetch(`${IMPORT_TAX_BASE}/${id}`, {
    method: "DELETE",
  });
}

/**
 * GET /api/v1/tax/import-taxes/imports — lịch sử import thuế phân trang, lọc theo khoảng ngày
 * (yyyy-MM-dd, có thể rỗng). Item không kèm details (lấy lazy qua getImportTaxJob khi expand).
 */
export async function fetchImportTaxHistory(
  page: number,
  size: number,
  from: string,
  to: string,
  q?: string,
): Promise<ImportTaxJobPage> {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (from) params.set("from", from);
  if (to) params.set("to", to);
  // Tìm theo TÊN FILE đã import (chứa chuỗi, không phân biệt hoa thường).
  if (q) params.set("q", q);
  const res = await apiFetch(`${IMPORT_TAX_BASE}/imports?${params.toString()}`, {
    schema: importTaxJobPageEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được lịch sử import thuế");
  }
  return res.data;
}

/** GET /api/v1/tax/import-taxes/imports/{jobId} — chi tiết 1 job import thuế (kèm cảnh báo). */
export async function getImportTaxJob(jobId: string): Promise<ImportTaxJob> {
  const res = await apiFetch(`${IMPORT_TAX_BASE}/imports/${encodeURIComponent(jobId)}`, {
    schema: importTaxJobEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Không lấy được chi tiết job import thuế");
  }
  return res.data;
}

/**
 * POST /api/v1/tax/import-taxes/imports/{jobId}/revoke — thu hồi 1 lần import: xoá mềm toàn bộ thuế
 * được import trong cùng file (batch). Trả job đã cập nhật (revokedAt set).
 */
export async function revokeImportTaxJob(jobId: string): Promise<ImportTaxJob> {
  const res = await apiFetch(`${IMPORT_TAX_BASE}/imports/${encodeURIComponent(jobId)}/revoke`, {
    method: "POST",
    schema: importTaxJobEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Thu hồi import thuế không có dữ liệu job");
  }
  return res.data;
}
