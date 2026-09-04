import { ApiError, apiFetch } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import {
  shipImportHistorySchema,
  shipImportJobResponseSchema,
  shipWeightImportSchema,
  shipWeightTableSchema,
  shipWeightWorkshopListSchema,
  type ShipWeightImportResult,
  type ShipWeightTable,
  type ShipImportHistory,
  type ShipImportJob,
  type ShipWeightWorkshop,
} from "../schemas/supplier-ship-schema";

const BASE = "/api/v1/supplier-ship-prices";

const workshopsEnvelope = apiEnvelope(shipWeightWorkshopListSchema);
const tableEnvelope = apiEnvelope(shipWeightTableSchema);
const importEnvelope = apiEnvelope(shipWeightImportSchema);
const historyEnvelope = apiEnvelope(shipImportHistorySchema);
const jobEnvelope = apiEnvelope(shipImportJobResponseSchema);

/** GET /workshops — xưởng nào đang có giá ship theo cân (để dựng dropdown). */
export async function fetchShipWeightWorkshops(): Promise<ShipWeightWorkshop[]> {
  const res = await apiFetch(`${BASE}/workshops`, { schema: workshopsEnvelope });
  return res.data ?? [];
}

/** GET ?workshopKey=&date= — bảng giá của xưởng ở đợt hiệu lực vào ngày xem (rỗng = hôm nay). */
export async function fetchShipWeightTable(
  workshopKey: string,
  date: string,
): Promise<ShipWeightTable | null> {
  const params = new URLSearchParams({ workshopKey });
  if (date) {
    params.set("date", date);
  }
  const res = await apiFetch(`${BASE}?${params.toString()}`, { schema: tableEnvelope });
  return res.data ?? null;
}

/** POST /imports — nạp file (đồng bộ): trả luôn số dòng/bậc đã ghi. */
export async function submitShipWeightImport(
  file: File,
  workshopKey: string,
  applyFrom: string,
  applyTo?: string,
): Promise<ShipWeightImportResult> {
  const formData = new FormData();
  formData.append("file", file);
  formData.append("workshopKey", workshopKey);
  formData.append("applyFrom", applyFrom);
  if (applyTo) {
    formData.append("applyTo", applyTo);
  }
  const res = await apiFetch(`${BASE}/imports`, {
    method: "POST",
    body: formData,
    schema: importEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Phản hồi import không có dữ liệu");
  }
  return res.data;
}

/** GET /imports — lịch sử import (mới nhất trước), lọc ngày tạo + tên file. */
export async function fetchShipImportHistory(
  page: number,
  size: number,
  from: string,
  to: string,
  q: string,
): Promise<ShipImportHistory | null> {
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
  const res = await apiFetch(`${BASE}/imports?${params.toString()}`, { schema: historyEnvelope });
  return res.data ?? null;
}

/** POST /imports/{id}/revoke — thu hồi 1 lần import (tắt bậc giá của batch đó). */
export async function revokeShipImport(id: string): Promise<ShipImportJob> {
  const res = await apiFetch(`${BASE}/imports/${id}/revoke`, {
    method: "POST",
    schema: jobEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Phản hồi thu hồi không có dữ liệu");
  }
  return res.data;
}
