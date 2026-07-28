import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  exportReconciliationResultsCsv,
  fetchReconciliationLineResults,
  fetchReconciliationResults,
  fetchTierDiffPreview,
  importAndReconcile,
  importLineCorrections,
  supplementPaymentHistory,
  fetchSellerSummaries,
  fetchSellerDailySummaries,
  saveSellerNote,
  exportSellerSummariesCsv,
  fetchFactorySummaries,
  fetchPaymentDateRange,
  fetchCheckDetail,
  exportCheckDetailXlsx,
  saveCheckDetailNote,
  importRefunds,
  importRemakes,
  repriceWithCurrentPrices,
  exportSellerDailySummariesExcel,
  type SellerDateRange,
} from "../api/reconciliation-api";
import type { CheckDetailPage, SellerSummaryList } from "../schemas/reconciliation-schema";
import { useToastStore } from "@/stores/toast-store";

/** Thông báo khi khoảng ngày đã chọn không có dữ liệu nào để xuất (BE trả body rỗng). */
const EMPTY_EXPORT_MSG = "Khoảng ngày đã chọn không có dữ liệu — không xuất được file.";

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
      void queryClient.invalidateQueries({ queryKey: ["sale-report-import-job"] });
      // Trang danh sách import hiển thị số khớp/lệch theo job → phải refetch khi đối soát tính lại.
      void queryClient.invalidateQueries({ queryKey: ["sale-report-import-history"] });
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
      // Sửa đối soát tính lại số cấp order (buyerPaidSelf/base/ship/tax…) → 3 tab dưới đọc cùng
      // snapshot cũng phải refetch để không hiện số cũ.
      void queryClient.invalidateQueries({ queryKey: ["sale-report-seller-summaries"] });
      void queryClient.invalidateQueries({ queryKey: ["sale-report-factory-summaries"] });
      void queryClient.invalidateQueries({ queryKey: ["sale-report-check-detail"] });
      // Bản what-if chênh lệch giá theo tier bù "Buyer Paid thực tế" từ snapshot → cũng refetch.
      void queryClient.invalidateQueries({ queryKey: ["sale-report-tier-diff-preview"] });
      void queryClient.invalidateQueries({ queryKey: ["sale-report-import-job"] });
      // Trang danh sách import hiển thị số khớp/lệch theo job → phải refetch khi đối soát tính lại.
      void queryClient.invalidateQueries({ queryKey: ["sale-report-import-history"] });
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
  from?: string,
  to?: string,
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
      from ?? "",
      to ?? "",
    ],
    queryFn: () =>
      fetchReconciliationResults(jobId ?? "", page, size, partner, status, orderId, from, to),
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
    mutationFn: async (opts: {
      mismatchOnly?: boolean;
      partner?: string;
      from?: string;
      to?: string;
    }) => {
      const { blob, filename } = await exportReconciliationResultsCsv(jobId ?? "", opts);
      const mismatchOnly = opts.mismatchOnly ?? false;
      // BE trả body rỗng khi không có order (lệch) → KHÔNG tải file, báo cho người dùng.
      if (blob.size === 0) {
        return { exported: false, mismatchOnly };
      }
      // Tên file do BE đặt theo khoảng payment_date (Content-Disposition); fallback nếu không đọc được.
      triggerBlobDownload(blob, filename ?? `doi-soat-${mismatchOnly ? "chua-khop" : "tat-ca"}.csv`);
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
  from?: string,
  to?: string,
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
      from ?? "",
      to ?? "",
    ],
    queryFn: () =>
      fetchReconciliationLineResults(jobId ?? "", page, size, partner, status, orderId, from, to),
    enabled: jobId !== null,
    placeholderData: keepPreviousData,
  });
}

/**
 * XEM CHÊNH LỆCH GIÁ THEO TIER (what-if): tính lại đối soát các đơn của 1 seller như thể seller ở
 * {@code targetTier}. Chỉ chạy khi đã chọn seller (enabled). keepPreviousData để đổi tier không nháy
 * bảng trống.
 */
export function useTierDiffPreview(
  jobId: string | null,
  sellerId: string,
  targetTier: number,
  page: number,
  size: number,
  orderId?: string,
) {
  return useQuery({
    queryKey: [
      "sale-report-tier-diff-preview",
      jobId,
      sellerId,
      targetTier,
      page,
      size,
      orderId ?? "",
    ],
    queryFn: () => fetchTierDiffPreview(jobId ?? "", sellerId, targetTier, page, size, orderId),
    enabled: jobId !== null && sellerId !== "",
    placeholderData: keepPreviousData,
  });
}

/**
 * Hook lấy báo cáo Seller cho job. Lọc theo payment_date khi {@code range.from}/{@code range.to} có
 * giá trị (YYYY-MM-DD). keepPreviousData để đổi khoảng ngày không nháy bảng trống.
 */
export function useSellerSummaries(jobId: string | null, range: SellerDateRange = {}) {
  return useQuery({
    queryKey: ["sale-report-seller-summaries", jobId, range.from ?? "", range.to ?? ""],
    queryFn: () => fetchSellerSummaries(jobId ?? "", range),
    enabled: jobId !== null,
    placeholderData: keepPreviousData,
  });
}

/** Hook lấy báo cáo Seller theo ngày cho job. */
export function useSellerDailySummaries(jobId: string | null, range: SellerDateRange = {}) {
  return useQuery({
    queryKey: ["sale-report-seller-daily-summaries", jobId, range.from ?? "", range.to ?? ""],
    queryFn: () => fetchSellerDailySummaries(jobId ?? "", range),
    enabled: jobId !== null,
    placeholderData: keepPreviousData,
  });
}

/**
 * Lưu ghi chú (note) cho 1 seller với optimistic update: ghi ngay vào cache để ô không bị nháy về
 * rỗng trong lúc chờ server, lỗi thì rollback. Xong thì refetch để đồng bộ với server.
 */
export function useSaveSellerNote(jobId: string | null) {
  const queryClient = useQueryClient();
  const filter = { queryKey: ["sale-report-seller-summaries", jobId] as const };
  return useMutation({
    mutationFn: (vars: { sellerId: string; note: string }) =>
      saveSellerNote(jobId ?? "", vars.sellerId, vars.note),
    onMutate: async (vars: { sellerId: string; note: string }) => {
      // Dừng refetch đang chạy để không ghi đè bản optimistic.
      await queryClient.cancelQueries(filter);
      const snapshots = queryClient.getQueriesData<SellerSummaryList>(filter);
      for (const [key, data] of snapshots) {
        if (!data) continue;
        queryClient.setQueryData<SellerSummaryList>(
          key,
          data.map((s) => (s.sellerId === vars.sellerId ? { ...s, note: vars.note } : s)),
        );
      }
      return { snapshots };
    },
    onError: (_err, _vars, context) => {
      // Rollback toàn bộ cache đã sửa nếu lưu thất bại.
      for (const [key, data] of context?.snapshots ?? []) {
        queryClient.setQueryData(key, data);
      }
    },
    onSettled: () => {
      void queryClient.invalidateQueries(filter);
    },
  });
}

/** Hook xuất báo cáo Seller của job ra CSV (theo cùng khoảng payment_date đang lọc). */
export function useExportSellerSummaries(jobId: string | null) {
  return useMutation({
    mutationFn: async (range: SellerDateRange = {}) => {
      const { blob, filename } = await exportSellerSummariesCsv(jobId ?? "", range);
      if (blob.size === 0) {
        useToastStore.getState().show(EMPTY_EXPORT_MSG, "info");
        return;
      }
      triggerBlobDownload(blob, filename ?? "bao-cao-seller.csv");
    },
  });
}

/** Hook xuất báo cáo Seller theo ngày ra Excel (theo cùng khoảng payment_date đang lọc). */
export function useExportSellerDailySummaries(jobId: string | null) {
  return useMutation({
    mutationFn: async (range: SellerDateRange = {}) => {
      const { blob, filename } = await exportSellerDailySummariesExcel(jobId ?? "", range);
      if (blob.size === 0) {
        useToastStore.getState().show(EMPTY_EXPORT_MSG, "info");
        return;
      }
      triggerBlobDownload(blob, filename ?? "bao-cao-seller-theo-ngay.xlsx");
    },
  });
}

/** Hook lấy báo cáo xưởng của job. Lọc theo payment_date như báo cáo Seller. */
export function useFactorySummaries(jobId: string | null, range: SellerDateRange = {}) {
  return useQuery({
    queryKey: ["sale-report-factory-summaries", jobId, range.from ?? "", range.to ?? ""],
    queryFn: () => fetchFactorySummaries(jobId ?? "", range),
    enabled: jobId !== null,
    placeholderData: keepPreviousData,
  });
}

/** Khoảng payment_date (min–max) của job — để đặt tên file xuất báo cáo nhóm xưởng khi không lọc ngày. */
export function usePaymentDateRange(jobId: string | null) {
  return useQuery({
    queryKey: ["sale-report-payment-date-range", jobId],
    queryFn: () => fetchPaymentDateRange(jobId ?? ""),
    enabled: jobId !== null,
    staleTime: 5 * 60 * 1000,
  });
}

/** Import file refund cho job → refetch báo cáo nhóm xưởng (Refund quantity/Amount refund đổi). */
export function useImportRefunds(jobId: string | null) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (file: File) => importRefunds(jobId ?? "", file),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["sale-report-factory-summaries"] });
    },
  });
}

/**
 * Import file "Order Remake List" → loại package cũ bị remade + tính lại snapshot. Refetch mọi báo
 * cáo đọc từ snapshot (giống import sửa đối soát) để bảng/thống kê cập nhật ngay.
 */
export function useImportRemakes(jobId: string | null) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (file: File) => importRemakes(jobId ?? "", file),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["sale-report-recon-results"] });
      void queryClient.invalidateQueries({ queryKey: ["sale-report-recon-line-results"] });
      void queryClient.invalidateQueries({ queryKey: ["sale-report-orders"] });
      void queryClient.invalidateQueries({ queryKey: ["sale-report-seller-summaries"] });
      void queryClient.invalidateQueries({ queryKey: ["sale-report-factory-summaries"] });
      void queryClient.invalidateQueries({ queryKey: ["sale-report-check-detail"] });
      void queryClient.invalidateQueries({ queryKey: ["sale-report-tier-diff-preview"] });
      void queryClient.invalidateQueries({ queryKey: ["sale-report-import-job"] });
      // Trang danh sách import hiển thị số khớp/lệch theo job → phải refetch khi remake tính lại.
      void queryClient.invalidateQueries({ queryKey: ["sale-report-import-history"] });
    },
  });
}

/**
 * ĐỐI SOÁT LẠI PHẦN LỆCH THEO BẢNG GIÁ HIỆN TẠI (sau khi bổ sung bảng giá còn thiếu). Refetch mọi
 * báo cáo đọc từ snapshot (giống import remake) vì số tự tính cấp order/line đều có thể đổi.
 */
export function useRepriceReconciliation(jobId: string | null) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () => repriceWithCurrentPrices(jobId ?? ""),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["sale-report-recon-results"] });
      void queryClient.invalidateQueries({ queryKey: ["sale-report-recon-line-results"] });
      void queryClient.invalidateQueries({ queryKey: ["sale-report-orders"] });
      void queryClient.invalidateQueries({ queryKey: ["sale-report-seller-summaries"] });
      void queryClient.invalidateQueries({ queryKey: ["sale-report-seller-daily-summaries"] });
      void queryClient.invalidateQueries({ queryKey: ["sale-report-factory-summaries"] });
      void queryClient.invalidateQueries({ queryKey: ["sale-report-check-detail"] });
      void queryClient.invalidateQueries({ queryKey: ["sale-report-tier-diff-preview"] });
      void queryClient.invalidateQueries({ queryKey: ["sale-report-import-job"] });
      // Trang danh sách import hiển thị số khớp/lệch theo job → phải refetch khi tính lại giá.
      void queryClient.invalidateQueries({ queryKey: ["sale-report-import-history"] });
    },
  });
}

/**
 * Hook lấy báo cáo Check detail của job (phân trang server-side). Lọc theo payment_date như báo cáo
 * Seller/xưởng. {@code active} cho phép lazy fetch — chỉ gọi API khi tab Check detail được chọn.
 */
export function useCheckDetail(
  jobId: string | null,
  page: number,
  size: number,
  range: SellerDateRange = {},
  search?: string,
  sellerIds?: string[],
  notes?: string[],
  sups?: string[],
  paymentDates?: string[],
  buyerPaidSelfs?: string[],
  buyerPaidActuals?: string[],
  cls?: string[],
  totalSelfWithFees?: string[],
  buyerPaidCmss?: string[],
  diffSelfCmss?: string[],
  scanlabels?: string[],
  discounts?: string[],
  sellerPaidReports?: string[],
  active = true,
) {
  return useQuery({
    queryKey: [
      "sale-report-check-detail",
      jobId,
      page,
      size,
      range.from ?? "",
      range.to ?? "",
      search ?? "",
      sellerIds ? sellerIds.join(",") : "",
      notes ? notes.join(",") : "",
      sups ? sups.join(",") : "",
      paymentDates ? paymentDates.join(",") : "",
      buyerPaidSelfs ? buyerPaidSelfs.join(",") : "",
      buyerPaidActuals ? buyerPaidActuals.join(",") : "",
      cls ? cls.join(",") : "",
      totalSelfWithFees ? totalSelfWithFees.join(",") : "",
      buyerPaidCmss ? buyerPaidCmss.join(",") : "",
      diffSelfCmss ? diffSelfCmss.join(",") : "",
      scanlabels ? scanlabels.join(",") : "",
      discounts ? discounts.join(",") : "",
      sellerPaidReports ? sellerPaidReports.join(",") : "",
    ],
    queryFn: () =>
      fetchCheckDetail(
        jobId ?? "",
        page,
        size,
        range,
        search,
        sellerIds,
        notes,
        sups,
        paymentDates,
        buyerPaidSelfs,
        buyerPaidActuals,
        cls,
        totalSelfWithFees,
        buyerPaidCmss,
        diffSelfCmss,
        scanlabels,
        discounts,
        sellerPaidReports,
      ),
    enabled: jobId !== null && active,
    placeholderData: keepPreviousData,
  });
}

/** Lưu ghi chú cho 1 order trong Check detail (optimistic như seller). */
export function useSaveCheckDetailNote(jobId: string | null) {
  const queryClient = useQueryClient();
  const filter = { queryKey: ["sale-report-check-detail", jobId] as const };
  return useMutation({
    mutationFn: (vars: { orderId: string; note: string }) =>
      saveCheckDetailNote(jobId ?? "", vars.orderId, vars.note),
    onMutate: async (vars: { orderId: string; note: string }) => {
      await queryClient.cancelQueries(filter);
      const snapshots = queryClient.getQueriesData<CheckDetailPage>(filter);
      for (const [key, data] of snapshots) {
        if (!data) continue;
        queryClient.setQueryData<CheckDetailPage>(key, {
          ...data,
          items: data.items.map((r) =>
            r.orderId === vars.orderId ? { ...r, note: vars.note } : r,
          ),
        });
      }
      return { snapshots };
    },
    onError: (_err, _vars, context) => {
      for (const [key, data] of context?.snapshots ?? []) {
        queryClient.setQueryData(key, data);
      }
    },
    onSettled: () => {
      void queryClient.invalidateQueries(filter);
    },
  });
}

/** Hook xuất Check detail ra .xlsx (theo khoảng payment_date đang lọc). */
export function useExportCheckDetail(jobId: string | null) {
  return useMutation({
    mutationFn: async (range: SellerDateRange = {}) => {
      const { blob, filename } = await exportCheckDetailXlsx(jobId ?? "", range);
      if (blob.size === 0) {
        useToastStore.getState().show(EMPTY_EXPORT_MSG, "info");
        return;
      }
      triggerBlobDownload(blob, filename ?? "check-detail.xlsx");
    },
  });
}
