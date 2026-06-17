import { ApiError, apiFetch } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import {
  euTaxRateListSchema,
  usTaxRateListSchema,
  type EuTaxRate,
  type UsTaxRate,
} from "../schemas/tax-schema";

const euEnvelope = apiEnvelope(euTaxRateListSchema);
const usEnvelope = apiEnvelope(usTaxRateListSchema);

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
