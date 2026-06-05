import { useMutation, useQuery } from "@tanstack/react-query";
import { getPriceImportJob, submitPriceImport } from "../api/price-import-api";

/** Upload file giá bán → trả job PENDING (component lưu jobId rồi poll). */
export function useSubmitPriceImport() {
  return useMutation({ mutationFn: (file: File) => submitPriceImport(file) });
}

/** Poll trạng thái job: 1.5s/lần khi PENDING/RUNNING, dừng khi SUCCEEDED/FAILED. */
export function usePriceImportJob(jobId: string | null) {
  return useQuery({
    queryKey: ["price-import-job", jobId],
    queryFn: () => getPriceImportJob(jobId ?? ""),
    enabled: jobId !== null,
    refetchInterval: (query) => {
      const status = query.state.data?.status;
      return status === "PENDING" || status === "RUNNING" ? 1500 : false;
    },
  });
}
