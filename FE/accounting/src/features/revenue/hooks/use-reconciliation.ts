import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  exportReconciliationResultsCsv,
  fetchReconciliationLineResults,
  fetchReconciliationResults,
  importAndReconcile,
  importLineCorrections,
  supplementPaymentHistory,
  fetchSellerSummaries,
  exportSellerSummariesCsv,
} from "../api/reconciliation-api";

/**
 * BỔ SUNG payment_history cho 1 job (độc lập): upload file → cập nhật buyer_paid_actual + status cho
 * các order có trong file. Xong thì refetch kết quả đối soát để bảng cập nhật.
 */
export function useSupplementPaymentHistory(jobId: string | null) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (file: File) => supplementPaymentHistory(jobId ?? "", file),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["sale-report-recon-results"] });
      void queryClient.invalidateQueries({ queryKey: ["sale-report-recon-line-results"] });
      void queryClient.invalidateQueries({ queryKey: ["sale-report-orders"] });
    },
  });
}

/**
 * Import file "đơn chưa khớp" đã sửa → ghi đè dòng + tính lại trạng thái. Xong refetch kết quả đối
 * soát để bảng cập nhật trạng thái mới.
 */
export function useImportLineCorrections(jobId: string | null) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (file: File) => importLineCorrections(jobId ?? "", file),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["sale-report-recon-results"] });
      void queryClient.invalidateQueries({ queryKey: ["sale-report-recon-line-results"] });
      void queryClient.invalidateQueries({ queryKey: ["sale-report-orders"] });
    },
  });
}

/** Kích hoạt tải file Blob trên trình duyệt (tạo object URL tạm rồi click thẻ a ẩn). */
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

/** Upload file → import + đối soát 1 bước, trả kết quả ngay (không poll). */
export function useImportAndReconcile() {
  return useMutation({ mutationFn: (file: File) => importAndReconcile(file) });
}

/**
 * Kết quả đối soát ĐÃ LƯU của 1 job (snapshot order-level) — trang chi tiết ghép cạnh dữ liệu
 * report. Cùng page/size với /records để khớp tập order theo trang.
 */
export function useReconciliationResults(
  jobId: string | null,
  page: number,
  size: number,
  partner?: string,
  status?: string,
  orderId?: string,
) {
  return useQuery({
    queryKey: [
      "sale-report-recon-results",
      jobId,
      page,
      size,
      partner ?? "",
      status ?? "",
      orderId ?? "",
    ],
    queryFn: () => fetchReconciliationResults(jobId ?? "", page, size, partner, status, orderId),
    enabled: jobId !== null,
    placeholderData: keepPreviousData,
  });
}

/**
 * Tải CSV kết quả đối soát của 1 job. Tham số mutation: {@code mismatchOnly} (chỉ đơn chưa khớp) và
 * {@code partner} (lọc theo partner đang xem). Tự kích hoạt download khi xong.
 */
export function useExportReconciliationResults(jobId: string | null) {
  return useMutation({
    mutationFn: async (opts: { mismatchOnly?: boolean; partner?: string }) => {
      const blob = await exportReconciliationResultsCsv(jobId ?? "", opts);
      const mismatchOnly = opts.mismatchOnly ?? false;
      // BE trả body rỗng khi không có order (lệch) → KHÔNG tải file, báo cho người dùng.
      if (blob.size === 0) {
        return { exported: false, mismatchOnly };
      }
      const suffix = mismatchOnly ? "chua-khop" : "tat-ca";
      triggerBlobDownload(blob, `doi-soat-${jobId ?? "export"}-${suffix}.csv`);
      return { exported: true, mismatchOnly };
    },
  });
}

/** Kết quả đối soát PER-LINE đã lưu (cho trang chi tiết). Cùng page/size với /records. */
export function useReconciliationLineResults(
  jobId: string | null,
  page: number,
  size: number,
  partner?: string,
  status?: string,
  orderId?: string,
) {
  return useQuery({
    queryKey: [
      "sale-report-recon-line-results",
      jobId,
      page,
      size,
      partner ?? "",
      status ?? "",
      orderId ?? "",
    ],
    queryFn: () => fetchReconciliationLineResults(jobId ?? "", page, size, partner, status, orderId),
    enabled: jobId !== null,
    placeholderData: keepPreviousData,
  });
}

/** Hook lấy báo cáo Seller cho job. */
export function useSellerSummaries(jobId: string | null) {
  return useQuery({
    queryKey: ["sale-report-seller-summaries", jobId],
    queryFn: () => fetchSellerSummaries(jobId ?? ""),
    enabled: jobId !== null,
  });
}

/** Hook xuất báo cáo Seller của job ra CSV. */
export function useExportSellerSummaries(jobId: string | null) {
  return useMutation({
    mutationFn: async () => {
      const blob = await exportSellerSummariesCsv(jobId ?? "");
      triggerBlobDownload(blob, `bao-cao-seller-${jobId ?? "export"}.csv`);
    },
  });
}
