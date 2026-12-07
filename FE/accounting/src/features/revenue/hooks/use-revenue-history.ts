"use client";

import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useToastStore } from "@/stores/toast-store";
import {
  fetchRevenueHistory,
  fetchRevenueHistoryChanges,
  revokeRevenueHistory,
} from "../api/revenue-history-api";

/** Key gốc của lịch sử — các thao tác sửa kỳ (bổ sung, file sửa, remake, đối soát lại) invalidate nó. */
export const REVENUE_HISTORY_KEY = "revenue-history";

/** Mọi bảng / báo cáo của kỳ phụ thuộc kết quả đối soát — thu hồi xong phải tải lại hết. */
const RECON_KEYS = [
  "sale-report-recon-results",
  "sale-report-recon-line-results",
  "sale-report-orders",
  "sale-report-seller-summaries",
  "sale-report-seller-daily-summaries",
  "sale-report-factory-summaries",
  "sale-report-check-detail",
  "sale-report-import-job",
  "sale-report-import-history",
];

export function useRevenueHistory(jobId: string) {
  return useQuery({
    queryKey: [REVENUE_HISTORY_KEY, jobId],
    queryFn: () => fetchRevenueHistory(jobId),
  });
}

/** Thay đổi của 1 đợt — chỉ tải khi người dùng mở đợt đó. */
export function useRevenueHistoryChanges(params: {
  jobId: string;
  batchId: string | null;
  orderId: string;
  page: number;
  size: number;
}) {
  return useQuery({
    queryKey: [
      REVENUE_HISTORY_KEY,
      params.jobId,
      "changes",
      params.batchId,
      params.orderId,
      params.page,
    ],
    queryFn: () => fetchRevenueHistoryChanges({ ...params, batchId: params.batchId ?? "" }),
    enabled: params.batchId !== null,
    placeholderData: keepPreviousData,
  });
}

export function useRevokeRevenueHistory(jobId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (batchId: string) => revokeRevenueHistory(jobId, batchId),
    onSuccess: (res) => {
      void queryClient.invalidateQueries({ queryKey: [REVENUE_HISTORY_KEY, jobId] });
      for (const key of RECON_KEYS) {
        void queryClient.invalidateQueries({ queryKey: [key] });
      }
      useToastStore
        .getState()
        .show(`Đã thu hồi: ${res.ordersRestored} đơn trở về trạng thái trước đợt`, "success");
    },
  });
}
