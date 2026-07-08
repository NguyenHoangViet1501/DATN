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
