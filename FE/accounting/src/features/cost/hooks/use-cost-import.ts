import {
  keepPreviousData,
  useMutation,
  useQuery,
  useQueryClient,
} from "@tanstack/react-query";
import {
  fetchCostRecords,
  fetchCostReportImports,
  getCostReportImportJob,
  submitCostReportImport,
  supplementWorkshopCosts,
} from "../api/cost-import-api";

/** Upload file report (kèm file xưởng tùy chọn) → trả job PENDING (component lưu jobId rồi poll). */
export function useSubmitCostReportImport() {
  return useMutation({
    mutationFn: ({ file, workshopFile }: { file: File; workshopFile?: File | null }) =>
      submitCostReportImport(file, workshopFile),
  });
}

/** Bổ sung file xưởng cho 1 job đã import → refetch dữ liệu sau khi xong. */
export function useSupplementWorkshopCosts(jobId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (file: File) => supplementWorkshopCosts(jobId, file),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["cost-records", jobId] });
    },
  });
}

/** Poll trạng thái job: 1.5s/lần khi PENDING/RUNNING, dừng khi SUCCEEDED/FAILED. */
export function useCostReportImportJob(jobId: string | null) {
  return useQuery({
    queryKey: ["cost-import-job", jobId],
    queryFn: () => getCostReportImportJob(jobId ?? ""),
    enabled: jobId !== null,
    refetchInterval: (query) => {
      const status = query.state.data?.status;
      return status === "PENDING" || status === "RUNNING" ? 1500 : false;
    },
  });
}

/** Lịch sử import giá vốn phân trang + lọc khoảng ngày. */
export function useCostImportHistory(page: number, size: number, from: string, to: string) {
  return useQuery({
    queryKey: ["cost-import-history", page, size, from, to],
    queryFn: () => fetchCostReportImports(page, size, from, to),
    placeholderData: keepPreviousData,
  });
}

/** Dữ liệu giá vốn của 1 lần import (phân trang phẳng). Lọc theo orderId/trạng thái/khoảng payment_date. */
export function useCostRecords(
  jobId: string,
  page: number,
  size: number,
  filters?: { orderId?: string; status?: string; from?: string; to?: string },
) {
  const { orderId = "", status = "", from = "", to = "" } = filters ?? {};
  return useQuery({
    queryKey: ["cost-records", jobId, page, size, orderId, status, from, to],
    queryFn: () => fetchCostRecords(jobId, page, size, { orderId, status, from, to }),
    placeholderData: keepPreviousData,
  });
}
