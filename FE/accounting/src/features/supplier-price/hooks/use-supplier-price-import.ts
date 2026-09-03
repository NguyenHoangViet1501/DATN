import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  fetchSupplierImportHistory,
  getSupplierImportJob,
  revokeSupplierImportJob,
  submitSupplierPriceImport,
} from "../api/supplier-price-api";

const HISTORY_KEY = "supplier-import-history";

/** Upload file bảng giá trả sup kèm cửa sổ hiệu lực → job PENDING (component poll theo jobId). */
export function useSubmitSupplierPriceImport() {
  return useMutation({
    mutationFn: (vars: { file: File; applyFrom: string; applyTo?: string }) =>
      submitSupplierPriceImport(vars.file, vars.applyFrom, vars.applyTo),
  });
}

/** Lịch sử import phân trang + lọc khoảng ngày / tên file. Giữ data cũ khi đổi trang. */
export function useSupplierImportHistory(
  page: number,
  size: number,
  from: string,
  to: string,
  q?: string,
) {
  return useQuery({
    queryKey: [HISTORY_KEY, page, size, from, to, q],
    queryFn: () => fetchSupplierImportHistory(page, size, from, to, q),
    placeholderData: keepPreviousData,
  });
}

/** Poll trạng thái job: 1.5s/lần khi PENDING/RUNNING, dừng khi SUCCEEDED/FAILED. */
export function useSupplierImportJob(jobId: string | null) {
  return useQuery({
    queryKey: ["supplier-import-job", jobId],
    queryFn: () => getSupplierImportJob(jobId ?? ""),
    enabled: jobId !== null,
    refetchInterval: (query) => {
      const status = query.state.data?.status;
      return status === "PENDING" || status === "RUNNING" ? 1500 : false;
    },
  });
}

/** Thu hồi 1 lần import → refresh lịch sử VÀ bảng giá (giá của batch đã bị tắt). */
export function useRevokeSupplierImportJob() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (jobId: string) => revokeSupplierImportJob(jobId),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: [HISTORY_KEY] });
      void queryClient.invalidateQueries({ queryKey: ["supplier-catalog"] });
      void queryClient.invalidateQueries({ queryKey: ["supplier-catalog-variants"] });
    },
  });
}
