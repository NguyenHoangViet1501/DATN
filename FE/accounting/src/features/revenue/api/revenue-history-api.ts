import { z } from "zod";
import { ApiError, apiFetch } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import {
  revenueHistoryBatchSchema,
  revenueHistoryChangePageSchema,
  revenueRevokeSchema,
  type RevenueHistoryBatch,
  type RevenueHistoryChangePage,
  type RevenueRevokeResult,
} from "../schemas/revenue-history-schema";

const BASE = "/api/v1/sale-report-imports";

const listEnvelope = apiEnvelope(z.array(revenueHistoryBatchSchema));
const changesEnvelope = apiEnvelope(revenueHistoryChangePageSchema);
const revokeEnvelope = apiEnvelope(revenueRevokeSchema);

function historyPath(jobId: string): string {
  return `${BASE}/${encodeURIComponent(jobId)}/history`;
}

/** GET — các đợt thay đổi của kỳ đối soát, mới nhất trước. */
export async function fetchRevenueHistory(jobId: string): Promise<RevenueHistoryBatch[]> {
  const res = await apiFetch(historyPath(jobId), { schema: listEnvelope });
  return res.data ?? [];
}

/** GET — thay đổi của 1 đợt theo trang, lọc theo Order ID. */
export async function fetchRevenueHistoryChanges(params: {
  jobId: string;
  batchId: string;
  orderId: string;
  page: number;
  size: number;
}): Promise<RevenueHistoryChangePage> {
  const query = new URLSearchParams({ page: String(params.page), size: String(params.size) });
  if (params.orderId.trim()) {
    query.set("orderId", params.orderId.trim());
  }
  const res = await apiFetch(
    `${historyPath(params.jobId)}/${encodeURIComponent(params.batchId)}/changes?${query.toString()}`,
    { schema: changesEnvelope },
  );
  if (!res.data) {
    throw new ApiError(500, "Phản hồi không có danh sách thay đổi");
  }
  return res.data;
}

/** POST — thu hồi 1 đợt (chỉ đợt mới nhất chưa thu hồi). */
export async function revokeRevenueHistory(
  jobId: string,
  batchId: string,
): Promise<RevenueRevokeResult> {
  const res = await apiFetch(`${historyPath(jobId)}/${encodeURIComponent(batchId)}/revoke`, {
    method: "POST",
    schema: revokeEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Phản hồi không có kết quả thu hồi");
  }
  return res.data;
}
