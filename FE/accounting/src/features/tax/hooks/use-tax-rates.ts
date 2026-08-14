import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  createVatExemptSeller,
  fetchEuTaxRates,
  fetchUsTaxRates,
  fetchVatExemptSellers,
  previewVatExemptOracle,
  softDeleteVatExemptSeller,
  syncVatExemptSellersFromOracle,
} from "../api/tax-api";

const VAT_EXEMPT_KEY = ["tax", "vat-exempt-sellers"] as const;

/** Bảng thuế suất EU (IOSS). Bảng tham chiếu ít đổi → staleTime dài. */
export function useEuTaxRates() {
  return useQuery({
    queryKey: ["tax", "eu", "rates"],
    queryFn: fetchEuTaxRates,
    staleTime: 5 * 60 * 1000,
  });
}

/** Bảng thuế suất US theo bang. */
export function useUsTaxRates() {
  return useQuery({
    queryKey: ["tax", "us", "rates"],
    queryFn: fetchUsTaxRates,
    staleTime: 5 * 60 * 1000,
  });
}

/** Danh sách seller miễn VAT (chỉ approved). Master tra cứu ít đổi → staleTime dài. */
export function useVatExemptSellers() {
  return useQuery({
    queryKey: VAT_EXEMPT_KEY,
    queryFn: fetchVatExemptSellers,
    staleTime: 5 * 60 * 1000,
  });
}

/** Xem trước đồng bộ Oracle (không đổi dữ liệu). */
export function usePreviewVatExemptOracle() {
  return useMutation({ mutationFn: previewVatExemptOracle });
}

/** Xác nhận đồng bộ Oracle → invalidate list để bảng nạp lại dữ liệu mới. */
export function useSyncVatExemptSellersFromOracle() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: syncVatExemptSellersFromOracle,
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: VAT_EXEMPT_KEY });
    },
  });
}

/** Thêm seller thủ công → invalidate list. */
export function useCreateVatExemptSeller() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: createVatExemptSeller,
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: VAT_EXEMPT_KEY });
    },
  });
}

/** Xoá mềm 1 seller → invalidate list. */
export function useSoftDeleteVatExemptSeller() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => softDeleteVatExemptSeller(id),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: VAT_EXEMPT_KEY });
    },
  });
}

import {
  fetchImportTaxes,
  fetchImportTaxHistory,
  fetchImportTaxVariants,
  getImportTaxJob,
  importImportTaxCsv,
  revokeImportTaxJob,
  deleteImportTax,
} from "../api/tax-api";

const IMPORT_TAX_KEY = ["tax", "import-taxes"] as const;
const IMPORT_TAX_HISTORY_KEY = ["tax", "import-tax-history"] as const;

export function useImportTaxes(
  page: number,
  size: number,
  q?: string,
  tag?: string,
  calcType: string = "quantity",
  at?: string,
) {
  return useQuery({
    queryKey: [...IMPORT_TAX_KEY, page, size, q, tag, calcType, at],
    queryFn: () => fetchImportTaxes(page, size, q, tag, calcType, at),
    staleTime: 30 * 1000,
  });
}

export interface ImportTaxVariantRowKey {
  shortcode: string;
  size: string;
  locationId: string;
  calcType: string;
  /** Mốc xem thuế (yyyy-MM-dd) — thuế có hiệu lực theo ngày nên phải hỏi đúng cửa sổ. */
  at?: string;
}

export function useImportTaxVariants(key: ImportTaxVariantRowKey | null) {
  return useQuery({
    queryKey: [
      "import-tax-variants",
      key?.shortcode,
      key?.size,
      key?.locationId,
      key?.calcType,
      key?.at,
    ],
    queryFn: () =>
      key
        ? fetchImportTaxVariants(key.shortcode, key.size, key.locationId, key.calcType, key.at)
        : Promise.resolve([]),
    enabled: key !== null,
  });
}

export function useImportImportTaxCsv() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({
      file,
      calcType,
      applyFrom,
      applyTo,
    }: {
      file: File;
      calcType: string;
      applyFrom: string;
      applyTo?: string;
    }) => importImportTaxCsv(file, calcType, applyFrom, applyTo),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: IMPORT_TAX_KEY });
      void queryClient.invalidateQueries({ queryKey: IMPORT_TAX_HISTORY_KEY });
    },
  });
}

export function useDeleteImportTax() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: deleteImportTax,
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: IMPORT_TAX_KEY });
      void queryClient.invalidateQueries({ queryKey: ["import-tax-variants"] });
    },
  });
}

/** Lịch sử import thuế phân trang (10/trang) + lọc khoảng ngày. Giữ data cũ khi đổi trang. */
export function useImportTaxHistory(
  page: number,
  size: number,
  from: string,
  to: string,
  q?: string,
) {
  return useQuery({
    queryKey: [...IMPORT_TAX_HISTORY_KEY, page, size, from, to, q],
    queryFn: () => fetchImportTaxHistory(page, size, from, to, q),
    placeholderData: keepPreviousData,
  });
}

/** Chi tiết 1 job import thuế (lazy — chỉ fetch khi expand). */
export function useImportTaxJob(jobId: string | null) {
  return useQuery({
    queryKey: ["import-tax-job", jobId],
    queryFn: () => getImportTaxJob(jobId ?? ""),
    enabled: jobId !== null,
  });
}

/** Thu hồi 1 lần import thuế → refresh lịch sử + catalog (thuế đã đổi). */
export function useRevokeImportTaxJob() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (jobId: string) => revokeImportTaxJob(jobId),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: IMPORT_TAX_HISTORY_KEY });
      void queryClient.invalidateQueries({ queryKey: IMPORT_TAX_KEY });
      void queryClient.invalidateQueries({ queryKey: ["import-tax-variants"] });
    },
  });
}
