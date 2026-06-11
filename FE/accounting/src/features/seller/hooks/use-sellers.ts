import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { fetchSellers } from "../api/seller-api";

/** Danh sách kỳ tier seller (phân trang + tìm kiếm + lọc tier). Giữ data cũ khi đổi trang/bộ lọc. */
export function useSellers(page: number, size: number, q: string, tier: number | null) {
  return useQuery({
    queryKey: ["sellers", page, size, q, tier],
    queryFn: () => fetchSellers(page, size, q, tier),
    placeholderData: keepPreviousData,
  });
}
