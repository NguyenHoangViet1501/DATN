import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  fetchImportHistory,
  getPriceImportJob,
  revokeImportJob,
  submitPriceImport,
  submitTier6Import,
  type PriceSource,
} from "../api/price-import-api";

/**
 * Upload file giá bán (kèm loại giá: xưởng/KM) → job PENDING (component lưu jobId rồi poll). Giá
 * xưởng kèm cửa sổ hiệu lực: applyFrom (bắt buộc) + applyTo (tùy chọn), ISO datetime.
 */
export function useSubmitPriceImport() {
  return useMutation({
    mutationFn: (vars: { file: File; source: PriceSource; applyFrom?: string; applyTo?: string }) =>
      submitPriceImport(vars.file, vars.source, vars.applyFrom, vars.applyTo),
  });
}

/** Upload file giá tier 6 (đồng bộ) → trả thống kê; xong refresh catalog/variant để hiện giá mới. */
export function useSubmitTier6Import() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (file: File) => submitTier6Import(file),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["product-catalog"] });
      void queryClient.invalidateQueries({ queryKey: ["product-variants"] });
    },
  });
}

/** Thu hồi 1 lần import giá xưởng → refresh lịch sử + catalog (giá đã đổi). */
export function useRevokeImportJob() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (jobId: string) => revokeImportJob(jobId),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["price-import-history"] });
      void queryClient.invalidateQueries({ queryKey: ["product-catalog"] });
      void queryClient.invalidateQueries({ queryKey: ["product-variants"] });
    },
  });
}

/** Lịch sử import phân trang (10/trang) + lọc khoảng ngày. Giữ data cũ khi đổi trang. */
export function useImportHistory(
  page: number,
  size: number,
  from: string,
  to: string,
  q?: string,
) {
  return useQuery({
    queryKey: ["price-import-history", page, size, from, to, q],
    queryFn: () => fetchImportHistory(page, size, from, to, q),
    placeholderData: keepPreviousData,
  });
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
