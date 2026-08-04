import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  cancelSaleReportJob,
  exportSaleReportCsv,
  fetchSaleReportJob,
  fetchSaleReportResult,
  submitPackageSaleReportJob,
  submitSaleReportJob,
} from "../api/sale-report-api";

/** Kích hoạt tải file Blob trên trình duyệt. */
function triggerBlobDownload(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}

/** Tạo job async Sale report theo khoảng ngày → trả job (component lưu jobId rồi poll). */
export function useSubmitSaleReportJob() {
  return useMutation({
    mutationFn: ({ from, to }: { from: string; to: string }) => submitSaleReportJob(from, to),
  });
}

/** Tạo job async Sale report theo file Package IDs → trả job. */
export function useSubmitPackageSaleReportJob() {
  return useMutation({
    mutationFn: (file: File) => submitPackageSaleReportJob(file),
  });
}

/** Poll trạng thái job: 2s/lần khi PENDING/RUNNING, dừng khi SUCCEEDED/FAILED. */
export function useSaleReportJob(jobId: string | null) {
  return useQuery({
    queryKey: ["sale-report-job", jobId],
    queryFn: () => fetchSaleReportJob(jobId ?? ""),
    enabled: jobId !== null,
    retry: false,
    refetchOnWindowFocus: false,
    refetchOnReconnect: false,
    refetchInterval: (query) => {
      const status = query.state.data?.status;
      // Chỉ poll khi đang chạy; kết thúc (SUCCEEDED/FAILED/CANCELLED) → dừng hẳn.
      return status === "PENDING" || status === "RUNNING" ? 2000 : false;
    },
  });
}

/** Hủy job đang chạy → cập nhật ngay cache trạng thái (dừng poll). */
export function useCancelSaleReportJob() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (jobId: string) => cancelSaleReportJob(jobId),
    onSuccess: (job) => {
      queryClient.setQueryData(["sale-report-job", job.jobId], job);
    },
  });
}

/** Kết quả (headers + rows) — chỉ fetch khi job đã SUCCEEDED. */
export function useSaleReportResult(jobId: string | null, enabled: boolean) {
  return useQuery({
    queryKey: ["sale-report-result", jobId],
    queryFn: () => fetchSaleReportResult(jobId ?? ""),
    enabled: jobId !== null && enabled,
    retry: false,
    refetchOnWindowFocus: false,
    refetchOnReconnect: false,
    staleTime: 5 * 60_000,
  });
}

/** Tải CSV của job → tự kích hoạt download. */
export function useExportSaleReport() {
  return useMutation({
    mutationFn: async ({ jobId, filename }: { jobId: string; filename: string }) => {
      const { blob, filename: serverName } = await exportSaleReportCsv(jobId);
      if (blob.size === 0) {
        return { exported: false };
      }
      triggerBlobDownload(blob, serverName ?? filename);
      return { exported: true };
    },
  });
}
