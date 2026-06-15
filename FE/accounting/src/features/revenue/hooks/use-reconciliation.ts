import { keepPreviousData, useMutation, useQuery } from "@tanstack/react-query";
import {
  exportReconciliationResultsCsv,
  fetchReconciliationLineResults,
  fetchReconciliationResults,
  importAndReconcile,
} from "../api/reconciliation-api";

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
) {
  return useQuery({
    queryKey: ["sale-report-recon-results", jobId, page, size, partner ?? "", status ?? ""],
    queryFn: () => fetchReconciliationResults(jobId ?? "", page, size, partner, status),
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
      const suffix = opts.mismatchOnly ? "chua-khop" : "tat-ca";
      triggerBlobDownload(blob, `doi-soat-${jobId ?? "export"}-${suffix}.csv`);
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
) {
  return useQuery({
    queryKey: ["sale-report-recon-line-results", jobId, page, size, partner ?? "", status ?? ""],
    queryFn: () => fetchReconciliationLineResults(jobId ?? "", page, size, partner, status),
    enabled: jobId !== null,
    placeholderData: keepPreviousData,
  });
}
