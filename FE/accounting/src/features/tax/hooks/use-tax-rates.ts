import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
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
