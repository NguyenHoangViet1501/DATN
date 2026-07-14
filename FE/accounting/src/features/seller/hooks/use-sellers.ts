import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  deleteSellerTier,
  fetchSellers,
  importOracleSellerTiers,
  previewOracleSellerTiers,
  submitSellerTierImport,
} from "../api/seller-api";

/** Danh sách kỳ tier seller (phân trang + tìm kiếm + lọc tier + lọc tháng). Giữ data cũ khi đổi. */
export function useSellers(
  page: number,
  size: number,
  q: string,
  tier: number | null,
  month: string,
) {
  return useQuery({
    queryKey: ["sellers", page, size, q, tier, month],
    queryFn: () => fetchSellers(page, size, q, tier, month),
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

/** Xoá mềm 1 kỳ tier seller → refetch danh sách sau khi xong. */
export function useDeleteSellerTier() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => deleteSellerTier(id),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["sellers"] });
    },
  });
}

/** Xem trước tier seller query từ Oracle (đồng bộ, không đổi dữ liệu). */
export function usePreviewOracleSellerTiers() {
  return useMutation({ mutationFn: () => previewOracleSellerTiers() });
}

/** Cập nhật tier seller từ Oracle → refetch danh sách sau khi xong. */
export function useImportOracleSellerTiers() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () => importOracleSellerTiers(),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["sellers"] });
    },
  });
}
