import {
  keepPreviousData,
  useMutation,
  useQuery,
  useQueryClient,
} from "@tanstack/react-query";
import {
  fetchProductUpdateHistory,
  getProductUpdateJob,
  submitProductUpdate,
} from "../api/product-update-api";

/** Upload file master sản phẩm → job PENDING (component lưu jobId rồi poll). */
export function useSubmitProductUpdate() {
  return useMutation({
    mutationFn: (file: File) => submitProductUpdate(file),
  });
}

/** Lịch sử update sản phẩm phân trang (10/trang) + lọc khoảng ngày. Giữ data cũ khi đổi trang. */
export function useProductUpdateHistory(page: number, size: number, from: string, to: string) {
  return useQuery({
    queryKey: ["product-update-history", page, size, from, to],
    queryFn: () => fetchProductUpdateHistory(page, size, from, to),
    placeholderData: keepPreviousData,
  });
}

/** Lấy chi tiết 1 job (lazy khi mở dropdown) — không poll, không invalidate catalog. */
export function useProductUpdateJobDetail(jobId: string | null) {
  return useQuery({
    queryKey: ["product-update-job-detail", jobId],
    queryFn: () => getProductUpdateJob(jobId ?? ""),
    enabled: jobId !== null,
  });
}

/**
 * Poll trạng thái job cập nhật sản phẩm: 1.5s/lần khi PENDING/RUNNING, dừng khi SUCCEEDED/FAILED.
 * Khi xong (SUCCEEDED) refresh catalog/variant để hiện SKU mới.
 */
export function useProductUpdateJob(jobId: string | null) {
  const queryClient = useQueryClient();
  return useQuery({
    queryKey: ["product-update-job", jobId],
    queryFn: () => getProductUpdateJob(jobId ?? ""),
    enabled: jobId !== null,
    refetchInterval: (query) => {
      const status = query.state.data?.status;
      if (status === "PENDING" || status === "RUNNING") {
        return 1500;
      }
      if (status === "SUCCEEDED") {
        void queryClient.invalidateQueries({ queryKey: ["product-catalog"] });
        void queryClient.invalidateQueries({ queryKey: ["product-variants"] });
      }
      return false;
    },
  });
}
