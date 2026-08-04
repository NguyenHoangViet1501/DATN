import { useQuery } from "@tanstack/react-query";
import {
  fetchDashboardAnalytics,
  fetchDashboardFilterOptions,
} from "../api/dashboard-api";
import { type DashboardQueryFilter } from "../schemas/dashboard-schema";

/** Cache 5 phút: số liệu đối soát chỉ đổi khi kế toán hoàn thành thêm 1 kỳ import. */
const STALE_TIME_MS = 5 * 60 * 1000;

/**
 * Trần bộ nhớ cache: entry hết observer (người dùng đổi bộ lọc) thì bị GIẢI PHÓNG sau 5 phút. Đặt
 * tường minh thay vì dựa vào mặc định của TanStack Query để mức tiêu thụ RAM của trang này không đổi
 * theo cấu hình global.
 *
 * Mỗi entry ≈ 40–60 KB (16 số KPI + ≤31 điểm biểu đồ + 10 seller + ~22 xưởng), nên kể cả người dùng
 * bấm loạn 30 bộ lọc trong 5 phút thì trần cũng chỉ ≈ 1,8 MB rồi tự tụt xuống.
 */
const GC_TIME_MS = 5 * 60 * 1000;

export function useDashboardAnalytics(filters: DashboardQueryFilter = {}) {
  return useQuery({
    queryKey: [
      "dashboard-analytics",
      filters.period ?? "month",
      filters.from ?? "",
      filters.to ?? "",
      filters.sellerId ?? "",
      filters.factoryPartner ?? "",
    ],
    queryFn: () => fetchDashboardAnalytics(filters),
    staleTime: STALE_TIME_MS,
    gcTime: GC_TIME_MS,
    refetchOnWindowFocus: false,
  });
}

/**
 * Danh sách Seller / Xưởng đổ vào dropdown lọc. CHỈ phụ thuộc khoảng thời gian — nếu truyền cả
 * sellerId/factoryPartner thì mỗi lần chọn 1 giá trị, dropdown sẽ tự thu còn đúng giá trị đó.
 */
export function useDashboardFilterOptions(
  filters: Pick<DashboardQueryFilter, "period" | "from" | "to"> = {},
) {
  return useQuery({
    queryKey: [
      "dashboard-filter-options",
      filters.period ?? "month",
      filters.from ?? "",
      filters.to ?? "",
    ],
    queryFn: () => fetchDashboardFilterOptions(filters),
    staleTime: STALE_TIME_MS,
    gcTime: GC_TIME_MS,
    refetchOnWindowFocus: false,
  });
}
