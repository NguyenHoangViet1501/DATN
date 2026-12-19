import { apiFetch } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import {
  costAnalyticsSchema,
  type CostAnalytics,
  type CostAnalyticsFilter,
} from "../schemas/cost-dashboard-schema";

const envelope = apiEnvelope(costAnalyticsSchema);

/** Báo cáo gộp nhiều kỳ — nới timeout theo SLA Report API (§1.20). */
const REPORT_TIMEOUT_MS = 15_000;

/** GET /api/v1/dashboard/cost-analytics — toàn bộ số liệu tab Giá vốn trong 1 request. */
export async function fetchCostAnalytics(
  filters: CostAnalyticsFilter = {},
): Promise<CostAnalytics> {
  const params = new URLSearchParams();
  for (const key of ["period", "from", "to", "sellerId", "workshop"] as const) {
    const value = filters[key];
    if (value) {
      params.set(key, value);
    }
  }
  const query = params.toString();
  const res = await apiFetch(`/api/v1/dashboard/cost-analytics${query ? `?${query}` : ""}`, {
    schema: envelope,
    timeoutMs: REPORT_TIMEOUT_MS,
  });
  if (!res.data) {
    throw new Error("API dashboard/cost-analytics không trả về dữ liệu.");
  }
  return res.data;
}
