import { apiFetch } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import {
  dashboardAnalyticsDataSchema,
  dashboardFilterOptionsSchema,
  type DashboardAnalyticsData,
  type DashboardFilterOptions,
  type DashboardQueryFilter,
} from "../schemas/dashboard-schema";

const analyticsEnvelope = apiEnvelope(dashboardAnalyticsDataSchema);
const filterOptionsEnvelope = apiEnvelope(dashboardFilterOptionsSchema);

/** Truy vấn báo cáo có thể chạm nhiều kỳ dữ liệu — nới timeout theo SLA Report API (§1.20). */
const REPORT_TIMEOUT_MS = 15_000;

/** Chuỗi query dùng chung cho cả 2 endpoint dashboard (bỏ qua field rỗng). */
function toQueryString(filters: DashboardQueryFilter): string {
  const params = new URLSearchParams();
  if (filters.period) {
    params.set("period", filters.period);
  }
  if (filters.from) {
    params.set("from", filters.from);
  }
  if (filters.to) {
    params.set("to", filters.to);
  }
  if (filters.sellerId) {
    params.set("sellerId", filters.sellerId);
  }
  if (filters.factoryPartner) {
    params.set("factoryPartner", filters.factoryPartner);
  }
  const query = params.toString();
  return query ? `?${query}` : "";
}

/** Toàn bộ số liệu Dashboard (KPI, xu hướng, top seller, xưởng, trạng thái) trong 1 request. */
export async function fetchDashboardAnalytics(
  filters: DashboardQueryFilter = {},
): Promise<DashboardAnalyticsData> {
  const res = await apiFetch(`/api/v1/dashboard/analytics${toQueryString(filters)}`, {
    schema: analyticsEnvelope,
    timeoutMs: REPORT_TIMEOUT_MS,
  });
  if (!res.data) {
    throw new Error("API dashboard/analytics không trả về dữ liệu.");
  }
  return res.data;
}

/** Giá trị đổ 2 dropdown lọc (Seller / Xưởng) theo đúng kỳ đang xem. */
export async function fetchDashboardFilterOptions(
  filters: DashboardQueryFilter = {},
): Promise<DashboardFilterOptions> {
  const res = await apiFetch(`/api/v1/dashboard/filter-options${toQueryString(filters)}`, {
    schema: filterOptionsEnvelope,
    timeoutMs: REPORT_TIMEOUT_MS,
  });
  return res.data ?? { sellers: [], factoryPartners: [] };
}
