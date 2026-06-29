import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { fetchSellers, submitSellerTierImport } from "../api/seller-api";

/** Danh sách kỳ tier seller (phân trang + tìm kiếm + lọc tier). Giữ data cũ khi đổi trang/bộ lọc. */
export function useSellers(page: number, size: number, q: string, tier: number | null) {
  return useQuery({
    queryKey: ["sellers", page, size, q, tier],
    queryFn: () => fetchSellers(page, size, q, tier),
    placeholderData: keepPreviousData,
  });
}

/** Mutation nạp file CSV tier seller. */
export function useSubmitSellerTierImport() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (file: File) => submitSellerTierImport(file),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["sellers"] });
    },
  });
}
