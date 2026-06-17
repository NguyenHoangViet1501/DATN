import { useQuery } from "@tanstack/react-query";
import { fetchEuTaxRates, fetchUsTaxRates } from "../api/tax-api";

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
