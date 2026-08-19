import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  completeSaleReportImport,
  deleteSaleReportImport,
  fetchSaleReportImports,
  fetchSaleReportOrders,
  fetchSaleReportPartners,
  getSaleReportImportJob,
  renameSaleReportImport,
  reopenSaleReportImport,
  submitSaleReportImport,
} from "../api/sale-report-import-api";

/** Upload file Sale report → trả job PENDING (component lưu jobId rồi poll). */
export function useSubmitSaleReportImport() {
  return useMutation({
    mutationFn: ({ file, paymentFile }: { file: File; paymentFile?: File | null }) =>
      submitSaleReportImport(file, paymentFile),
  });
}

/** Poll trạng thái job: 1.5s/lần khi PENDING/RUNNING, dừng khi SUCCEEDED/FAILED. */
export function useSaleReportImportJob(jobId: string | null) {
  return useQuery({
    queryKey: ["sale-report-import-job", jobId],
    queryFn: () => getSaleReportImportJob(jobId ?? ""),
    enabled: jobId !== null,
    refetchInterval: (query) => {
      const status = query.state.data?.status;
      return status === "PENDING" || status === "RUNNING" ? 1500 : false;
    },
  });
}

/** Lịch sử import Sale report phân trang + lọc khoảng ngày + trạng thái hoàn thành (tab). */
export function useSaleReportImportHistory(
  page: number,
  size: number,
  from: string,
  to: string,
  completed: boolean,
  name: string,
) {
  return useQuery({
    queryKey: ["sale-report-import-history", page, size, from, to, completed, name],
    queryFn: () => fetchSaleReportImports(page, size, from, to, completed, name),
    placeholderData: keepPreviousData,
  });
}

/**
 * Đánh dấu đối soát đã/chưa hoàn thành → refetch list (job đổi tab) VÀ query job đơn lẻ (badge trạng
 * thái ở trang chi tiết cập nhật ngay).
 */
export function useSetImportCompleted() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ jobId, completed }: { jobId: string; completed: boolean }) =>
      completed ? completeSaleReportImport(jobId) : reopenSaleReportImport(jobId),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["sale-report-import-history"] });
      void queryClient.invalidateQueries({ queryKey: ["sale-report-import-job"] });
    },
  });
}

/** Đổi tên hiển thị của lần đối soát doanh thu → refresh lịch sử + trạng thái job. */
export function useRenameSaleReportImport() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ jobId, name }: { jobId: string; name: string }) =>
      renameSaleReportImport(jobId, name),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["sale-report-import-history"] });
      void queryClient.invalidateQueries({ queryKey: ["sale-report-import-job"] });
    },
  });
}

/** Xoá mềm 1 lần đối soát (chỉ job CHƯA hoàn thành) → refetch lịch sử để job biến mất khỏi list. */
export function useDeleteSaleReportImport() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (jobId: string) => deleteSaleReportImport(jobId),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["sale-report-import-history"] });
    },
  });
}

/** Dữ liệu 1 lần import gom theo order (cho trang xem chi tiết). Lọc theo partner khi truyền. */
export function useSaleReportOrders(
  jobId: string,
  page: number,
  size: number,
  partner?: string,
  status?: string,
  orderId?: string,
  from?: string,
  to?: string,
  sellerId?: string,
  enabled: boolean = true,
) {
  return useQuery({
    queryKey: [
      "sale-report-orders",
      jobId,
      page,
      size,
      partner ?? "",
      status ?? "",
      orderId ?? "",
      from ?? "",
      to ?? "",
      sellerId ?? "",
    ],
    queryFn: () =>
      fetchSaleReportOrders(jobId, page, size, partner, status, orderId, from, to, sellerId),
    enabled,
    placeholderData: keepPreviousData,
  });
}

/** Danh sách partner (distinct) của 1 lần import — đổ vào dropdown lọc. */
export function useSaleReportPartners(jobId: string) {
  return useQuery({
    queryKey: ["sale-report-partners", jobId],
    queryFn: () => fetchSaleReportPartners(jobId),
    staleTime: 5 * 60 * 1000,
  });
}
