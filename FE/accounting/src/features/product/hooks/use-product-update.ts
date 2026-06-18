import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { getProductUpdateJob, submitProductUpdate } from "../api/product-update-api";

/** Upload file master sản phẩm → job PENDING (component lưu jobId rồi poll). */
export function useSubmitProductUpdate() {
  return useMutation({
    mutationFn: (file: File) => submitProductUpdate(file),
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
