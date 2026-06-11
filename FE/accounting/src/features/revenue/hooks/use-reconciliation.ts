import { keepPreviousData, useMutation, useQuery } from "@tanstack/react-query";
import {
  fetchReconciliationLineResults,
  fetchReconciliationResults,
  importAndReconcile,
} from "../api/reconciliation-api";

/** Upload file → import + đối soát 1 bước, trả kết quả ngay (không poll). */
export function useImportAndReconcile() {
  return useMutation({ mutationFn: (file: File) => importAndReconcile(file) });
}

/**
 * Kết quả đối soát ĐÃ LƯU của 1 job (snapshot order-level) — trang chi tiết ghép cạnh dữ liệu
 * report. Cùng page/size với /records để khớp tập order theo trang.
 */
export function useReconciliationResults(jobId: string | null, page: number, size: number) {
  return useQuery({
    queryKey: ["sale-report-recon-results", jobId, page, size],
    queryFn: () => fetchReconciliationResults(jobId ?? "", page, size),
    enabled: jobId !== null,
    placeholderData: keepPreviousData,
  });
}

/** Kết quả đối soát PER-LINE đã lưu (cho trang chi tiết). Cùng page/size với /records. */
export function useReconciliationLineResults(jobId: string | null, page: number, size: number) {
  return useQuery({
    queryKey: ["sale-report-recon-line-results", jobId, page, size],
    queryFn: () => fetchReconciliationLineResults(jobId ?? "", page, size),
    enabled: jobId !== null,
    placeholderData: keepPreviousData,
  });
}
