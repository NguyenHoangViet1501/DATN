import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { fetchCostAnalytics } from "../api/cost-dashboard-api";
import { type CostAnalyticsFilter } from "../schemas/cost-dashboard-schema";

/** Cache 5 phút như dashboard doanh thu: số liệu chỉ đổi khi kế toán nhập / sửa kỳ đối soát. */
const STALE_TIME_MS = 5 * 60 * 1000;
const GC_TIME_MS = 5 * 60 * 1000;

export function useCostAnalytics(filters: CostAnalyticsFilter) {
  return useQuery({
    queryKey: [
      "dashboard-cost-analytics",
      filters.period ?? "month",
      filters.from ?? "",
      filters.to ?? "",
      filters.sellerId ?? "",
      filters.workshop ?? "",
    ],
    queryFn: () => fetchCostAnalytics(filters),
    staleTime: STALE_TIME_MS,
    gcTime: GC_TIME_MS,
    refetchOnWindowFocus: false,
    // Giữ số cũ trong lúc tải bộ lọc mới → thẻ / biểu đồ không nhấp nháy về trạng thái rỗng.
    placeholderData: keepPreviousData,
  });
}
