import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  appendSupplierCostReport,
  applySupplierCostWorkshopFile,
  deleteSupplierCostRecon,
  exportSupplierCostRecordsCsv,
  fetchSupplierCostInvoiceNos,
  fetchSupplierCostInvoiceSummaries,
  fetchSupplierCostSupplementDetails,
  fetchSupplierCostSupplements,
  fetchSupplierCostJobs,
  fetchSupplierCostPriceWindows,
  fetchSupplierCostRecords,
  getSupplierCostJob,
  recalcSupplierCostWindow,
  renameSupplierCostRecon,
  revokeSupplierCostSupplement,
  saveSupplierCostNote,
  setSupplierCostCompleted,
  submitSupplierCostRecon,
  type SupplierCostRecordFilters,
} from "../api/supplier-cost-api";

const JOBS_KEY = "supplier-cost-jobs";
const RECORDS_KEY = "supplier-cost-records";
const SUPPLEMENT_KEY = "supplier-cost-supplements";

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

/** Nạp Sale report → job PENDING (component poll theo jobId). */
export function useSubmitSupplierCostRecon() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (vars: { file: File; workshopFile?: File }) =>
      submitSupplierCostRecon(vars.file, vars.workshopFile),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: [JOBS_KEY] });
    },
  });
}

/** Lịch sử các lần đối soát (theo tab hoàn thành / chưa hoàn thành); giữ data cũ khi đổi trang. */
export function useSupplierCostJobs(
  page: number,
  size: number,
  from: string,
  to: string,
  q?: string,
  completed?: boolean,
) {
  return useQuery({
    queryKey: [JOBS_KEY, page, size, from, to, q, completed],
    queryFn: () => fetchSupplierCostJobs(page, size, from, to, q, completed),
    placeholderData: keepPreviousData,
  });
}

/** Xoá mềm 1 lần đối soát → refresh danh sách (job biến mất khỏi cả 2 tab). */
export function useDeleteSupplierCostRecon() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (jobId: string) => deleteSupplierCostRecon(jobId),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: [JOBS_KEY] });
    },
  });
}

/** Đánh dấu hoàn thành / đưa lại → refresh danh sách và chi tiết. */
export function useSetSupplierCostCompleted() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (vars: { jobId: string; completed: boolean }) =>
      setSupplierCostCompleted(vars.jobId, vars.completed),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: [JOBS_KEY] });
    },
  });
}

/**
 * Xuất CSV các dòng đối soát theo bộ lọc đang xem → tải file luôn. Trả {@code exported: false} khi
 * BE trả file rỗng (không có dòng nào khớp) để component nói rõ thay vì tải file trắng.
 */
export function useExportSupplierCostRecords(jobId: string | null) {
  return useMutation({
    mutationFn: async (filters: SupplierCostRecordFilters) => {
      const { blob, filename } = await exportSupplierCostRecordsCsv(jobId ?? "", filters);
      if (blob.size === 0) {
        return { exported: false };
      }
      triggerBlobDownload(blob, filename ?? "doi-soat-gia-von-tu-tinh.csv");
      return { exported: true };
    },
  });
}

/** Đổi tên hiển thị của lần đối soát → refresh danh sách + chi tiết job. */
export function useRenameSupplierCostRecon() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (vars: { jobId: string; name: string }) =>
      renameSupplierCostRecon(vars.jobId, vars.name),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: [JOBS_KEY] });
    },
  });
}

/** Poll trạng thái 1 lần đối soát: 1.5s/lần khi đang chạy, dừng khi xong. */
export function useSupplierCostJob(jobId: string | null) {
  return useQuery({
    queryKey: [JOBS_KEY, "detail", jobId],
    queryFn: () => getSupplierCostJob(jobId ?? ""),
    enabled: jobId !== null,
    refetchInterval: (query) => {
      const status = query.state.data?.status;
      return status === "PENDING" || status === "RUNNING" ? 1500 : false;
    },
  });
}

/** Dòng đối soát của 1 lần chạy + hàng tổng, theo bộ lọc. Giữ data cũ khi đổi trang/bộ lọc. */
export function useSupplierCostRecords(
  jobId: string | null,
  page: number,
  size: number,
  filters: SupplierCostRecordFilters = {},
) {
  return useQuery({
    queryKey: [RECORDS_KEY, jobId, page, size, filters],
    queryFn: () => fetchSupplierCostRecords(jobId ?? "", page, size, filters),
    enabled: jobId !== null,
    placeholderData: keepPreviousData,
  });
}

/** Invoice no. có trong lần đối soát (dropdown lọc hoá đơn). */
export function useSupplierCostInvoiceNos(jobId: string | null) {
  return useQuery({
    queryKey: [RECORDS_KEY, "invoices", jobId],
    queryFn: () => fetchSupplierCostInvoiceNos(jobId ?? ""),
    enabled: jobId !== null,
  });
}

/** Bổ sung Sale report → refresh job + dòng (có thêm dòng mới, tổng package đổi). */
export function useAppendSupplierCostReport(jobId: string | null) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (file: File) => appendSupplierCostReport(jobId ?? "", file),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: [JOBS_KEY] });
      void queryClient.invalidateQueries({ queryKey: [RECORDS_KEY] });
    },
  });
}

/** Lưu ghi chú kế toán của 1 package → refresh dòng. */
export function useSaveSupplierCostNote(jobId: string | null) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (vars: { orderId: string; packageId: string; note: string }) =>
      saveSupplierCostNote(jobId ?? "", vars.orderId, vars.packageId, vars.note),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: [RECORDS_KEY] });
    },
  });
}

/** Áp file invoice xưởng → refresh job + dòng (chênh lệch vừa được tính lại). */
export function useApplySupplierCostWorkshopFile(jobId: string | null) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (file: File) => applySupplierCostWorkshopFile(jobId ?? "", file),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: [JOBS_KEY] });
      void queryClient.invalidateQueries({ queryKey: [RECORDS_KEY] });
    },
  });
}

/** Thẻ "Tổng hợp invoice" của 1 lần đối soát (số theo xưởng, gom theo invoice no.). */
export function useSupplierCostInvoiceSummaries(jobId: string | null) {
  return useQuery({
    queryKey: ["supplier-cost-invoice-summary", jobId],
    queryFn: () => fetchSupplierCostInvoiceSummaries(jobId ?? ""),
    enabled: jobId !== null,
  });
}

/** Lịch sử các lần bổ sung của 1 lần đối soát (mới nhất trước). */
export function useSupplierCostSupplements(jobId: string | null) {
  return useQuery({
    queryKey: [SUPPLEMENT_KEY, jobId],
    queryFn: () => fetchSupplierCostSupplements(jobId ?? ""),
    enabled: jobId !== null,
  });
}

/** Chi tiết 1 lần bổ sung — chỉ chạy khi người dùng mở dropdown của batch đó. */
export function useSupplierCostSupplementDetails(
  jobId: string,
  batchId: string | null,
  page: number,
  size: number,
) {
  return useQuery({
    queryKey: [SUPPLEMENT_KEY, jobId, "detail", batchId, page, size],
    queryFn: () => fetchSupplierCostSupplementDetails(jobId, batchId ?? "", page, size),
    enabled: batchId !== null,
    placeholderData: keepPreviousData,
  });
}

/**
 * Thu hồi 1 lần bổ sung → làm mới lịch sử, bảng dòng đối soát và thông tin job (số đã đổi hết).
 */
export function useRevokeSupplierCostSupplement(jobId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (batchId: string) => revokeSupplierCostSupplement(jobId, batchId),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: [SUPPLEMENT_KEY, jobId] });
      void queryClient.invalidateQueries({ queryKey: [RECORDS_KEY, jobId] });
      void queryClient.invalidateQueries({ queryKey: [JOBS_KEY] });
    },
  });
}

/**
 * Các ĐỢT bảng giá dùng được cho nhóm package đã tích — chỉ chạy khi hộp thoại "đối soát lại theo
 * bảng giá" đang mở (danh sách phụ thuộc chính các package đang chọn).
 */
export function useSupplierCostPriceWindows(jobId: string, packageIds: string[], enabled: boolean) {
  return useQuery({
    queryKey: [RECORDS_KEY, jobId, "price-windows", [...packageIds].sort()],
    queryFn: () => fetchSupplierCostPriceWindows(jobId, packageIds),
    enabled: enabled && packageIds.length > 0,
  });
}

/** Đối soát lại theo đợt giá đã chọn → làm mới bảng dòng + thông tin job (số đã đổi). */
export function useRecalcSupplierCostWindow(jobId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (vars: { packageIds: string[]; applyFrom: string }) =>
      recalcSupplierCostWindow(jobId, vars.packageIds, vars.applyFrom),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: [RECORDS_KEY] });
      void queryClient.invalidateQueries({ queryKey: [JOBS_KEY] });
      // Lượt đối soát lại được ghi vào tab Lịch sử → làm mới luôn danh sách đó.
      void queryClient.invalidateQueries({ queryKey: [SUPPLEMENT_KEY, jobId] });
    },
  });
}
