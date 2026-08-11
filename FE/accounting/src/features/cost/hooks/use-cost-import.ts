import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  appendCostReport,
  completeCostReportImport,
  deleteCostReportImport,
  exportCostRecordsCsv,
  fetchCostInvoices,
  fetchCostInvoiceSummaries,
  fetchCostRecords,
  fetchCostReportImports,
  fetchCostSupplementDetails,
  fetchCostSupplements,
  fillCostInvoices,
  getCostReportImportJob,
  renameCostReportImport,
  reopenCostReportImport,
  revokeCostSupplement,
  saveCostNote,
  submitCostReportImport,
  submitMonthlyInvoiceImport,
  supplementWorkshopCosts,
} from "../api/cost-import-api";
import type { CostImportKind } from "../schemas/cost-import-schema";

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

/** Upload file report (kèm file xưởng tùy chọn) → trả job PENDING (component lưu jobId rồi poll). */
export function useSubmitCostReportImport() {
  return useMutation({
    mutationFn: ({ file, workshopFile }: { file: File; workshopFile?: File | null }) =>
      submitCostReportImport(file, workshopFile),
  });
}

/**
 * Upload file report cho kỳ INVOICE THEO THÁNG (`month` dạng yyyy-MM) → trả job PENDING để poll. BE
 * chỉ giữ đơn có ngày duyệt (D_ACCEPTED) trong tháng đó.
 */
export function useSubmitMonthlyInvoiceImport() {
  return useMutation({
    mutationFn: ({ file, month }: { file: File; month: string }) =>
      submitMonthlyInvoiceImport(file, month),
  });
}

/** Fill hoá đơn + số xưởng cho kỳ invoice theo tháng → refetch bảng (giá và trạng thái đã đổi). */
export function useFillCostInvoices(jobId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () => fillCostInvoices(jobId),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["cost-records", jobId] });
      void queryClient.invalidateQueries({ queryKey: ["cost-invoice-summary", jobId] });
      void queryClient.invalidateQueries({ queryKey: ["cost-invoices", jobId] });
      void queryClient.invalidateQueries({ queryKey: ["cost-import-job", jobId] });
      void queryClient.invalidateQueries({ queryKey: ["cost-import-history"] });
    },
  });
}

/** Bổ sung file xưởng cho 1 job đã import → refetch dữ liệu sau khi xong. */
export function useSupplementWorkshopCosts(jobId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (file: File) => supplementWorkshopCosts(jobId, file),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["cost-records", jobId] });
      void queryClient.invalidateQueries({ queryKey: ["cost-invoice-summary", jobId] });
      void queryClient.invalidateQueries({ queryKey: ["cost-import-job", jobId] });
      void queryClient.invalidateQueries({ queryKey: ["cost-import-history"] });
    },
  });
}

/** Bổ sung thêm file report vào job đã có → refetch dữ liệu + lịch sử (số dòng đổi). */
export function useAppendCostReport(jobId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (file: File) => appendCostReport(jobId, file),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["cost-records", jobId] });
      void queryClient.invalidateQueries({ queryKey: ["cost-invoice-summary", jobId] });
      void queryClient.invalidateQueries({ queryKey: ["cost-import-job", jobId] });
      void queryClient.invalidateQueries({ queryKey: ["cost-import-history"] });
    },
  });
}

/** Đổi tên hiển thị của job đối soát giá vốn → refresh lịch sử + trạng thái job. */
export function useRenameCostImport() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ jobId, name }: { jobId: string; name: string }) =>
      renameCostReportImport(jobId, name),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["cost-import-history"] });
      void queryClient.invalidateQueries({ queryKey: ["cost-import-job"] });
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

/**
 * Lịch sử import phân trang + lọc khoảng ngày + tab đã/chưa hoàn thành.
 *
 * @param completed null → lấy cả hai (tab invoice theo tháng không tách trạng thái này)
 * @param kind loại kỳ: COST_RECON (2 tab đối soát giá vốn) hoặc MONTHLY_INVOICE (tab theo tháng)
 */
export function useCostImportHistory(
  page: number,
  size: number,
  from: string,
  to: string,
  completed: boolean | null,
  name: string,
  kind: CostImportKind = "COST_RECON",
) {
  return useQuery({
    queryKey: ["cost-import-history", page, size, from, to, completed, name, kind],
    queryFn: () => fetchCostReportImports(page, size, from, to, completed, name, kind),
    placeholderData: keepPreviousData,
  });
}

/** Đánh dấu hoàn thành / đưa lại chưa hoàn thành 1 lần đối soát giá vốn → refresh lịch sử. */
export function useSetCostImportCompleted() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ jobId, completed }: { jobId: string; completed: boolean }) =>
      completed ? completeCostReportImport(jobId) : reopenCostReportImport(jobId),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["cost-import-history"] });
      void queryClient.invalidateQueries({ queryKey: ["cost-import-job"] });
    },
  });
}

/** Xoá mềm 1 lần đối soát giá vốn (chỉ job CHƯA hoàn thành) → refetch lịch sử. */
export function useDeleteCostImport() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (jobId: string) => deleteCostReportImport(jobId),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["cost-import-history"] });
    },
  });
}

/** Dữ liệu giá vốn của 1 lần import (phân trang phẳng). Lọc theo orderId/trạng thái/khoảng payment_date/ghi chú. */
export function useCostRecords(
  jobId: string,
  page: number,
  size: number,
  filters?: {
    orderId?: string | undefined;
    packageId?: string | undefined;
    status?: string | undefined;
    invoiceNo?: string | undefined;
    from?: string | undefined;
    to?: string | undefined;
    notes?: string[] | undefined;
  },
) {
  const { orderId = "", packageId = "", status = "", invoiceNo = "", from = "", to = "", notes } = filters ?? {};
  return useQuery({
    queryKey: ["cost-records", jobId, page, size, orderId, packageId, status, invoiceNo, from, to, notes],
    queryFn: () => fetchCostRecords(jobId, page, size, { orderId, packageId, status, invoiceNo, from, to, notes }),
    placeholderData: keepPreviousData,
  });
}


/** Lưu ghi chú cho 1 package (order + package) → refetch dữ liệu để hiện note mới. */
export function useSaveCostNote(jobId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({
      orderId,
      packageId,
      note,
    }: {
      orderId: string;
      packageId: string;
      note: string;
    }) => saveCostNote(jobId, orderId, packageId, note),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["cost-records", jobId] });
      void queryClient.invalidateQueries({ queryKey: ["cost-invoice-summary", jobId] });
    },
  });
}

/** Danh sách invoice_no distinct của job → nguồn cho dropdown lọc hóa đơn (cache 5 phút). */
export function useCostInvoices(jobId: string) {
  return useQuery({
    queryKey: ["cost-invoices", jobId],
    queryFn: () => fetchCostInvoices(jobId),
    staleTime: 5 * 60_000,
  });
}

/** Các thẻ tổng hợp theo số hoá đơn của kỳ (tab "Tổng hợp invoice"). */
export function useCostInvoiceSummaries(jobId: string) {
  return useQuery({
    queryKey: ["cost-invoice-summary", jobId],
    queryFn: () => fetchCostInvoiceSummaries(jobId),
  });
}

/** Tải CSV dữ liệu giá vốn theo bộ lọc (status=MISMATCH → chỉ package lệch). Tự kích hoạt download. */
export function useExportCostRecords(jobId: string) {
  return useMutation({
    mutationFn: async (filters: {
      orderId?: string | undefined;
      packageId?: string | undefined;
      status?: string | undefined;
      invoiceNo?: string | undefined;
      from?: string | undefined;
      to?: string | undefined;
      notes?: string[] | undefined;
    }) => {
      const { blob, filename } = await exportCostRecordsCsv(jobId, filters);
      if (blob.size === 0) {
        return { exported: false };
      }
      const mismatchOnly = filters.status === "MISMATCH";
      triggerBlobDownload(
        blob,
        filename ?? `doi-soat-gia-von${mismatchOnly ? "-lech" : "-tat-ca"}.csv`,
      );
      return { exported: true };
    },
  });
}

/** Lịch sử các lần import bổ sung của 1 kỳ (tab "Lịch sử bổ sung"). */
export function useCostSupplements(jobId: string) {
  return useQuery({
    queryKey: ["cost-supplements", jobId],
    queryFn: () => fetchCostSupplements(jobId),
  });
}

/** Chi tiết 1 lần bổ sung — chỉ fetch khi dropdown MỞ (jobId/batchId null = chưa mở). */
export function useCostSupplementDetails(
  jobId: string,
  batchId: string | null,
  page: number,
  size: number,
) {
  return useQuery({
    queryKey: ["cost-supplement-details", jobId, batchId, page, size],
    queryFn: () => fetchCostSupplementDetails(jobId, batchId ?? "", page, size),
    enabled: batchId !== null,
    placeholderData: keepPreviousData,
  });
}

/** Thu hồi 1 lần bổ sung → refresh lịch sử + bảng đối soát (giá và trạng thái đã đổi). */
export function useRevokeCostSupplement(jobId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (batchId: string) => revokeCostSupplement(jobId, batchId),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["cost-supplements", jobId] });
      void queryClient.invalidateQueries({ queryKey: ["cost-records", jobId] });
      void queryClient.invalidateQueries({ queryKey: ["cost-invoice-summary", jobId] });
      void queryClient.invalidateQueries({ queryKey: ["cost-import-job", jobId] });
      void queryClient.invalidateQueries({ queryKey: ["cost-import-history"] });
    },
  });
}
