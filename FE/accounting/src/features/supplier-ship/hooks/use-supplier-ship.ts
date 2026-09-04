import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  fetchShipImportHistory,
  fetchShipWeightTable,
  fetchShipWeightWorkshops,
  revokeShipImport,
  submitShipWeightImport,
} from "../api/supplier-ship-api";

/** Danh sách xưởng có giá ship theo cân. */
export function useShipWeightWorkshops() {
  return useQuery({
    queryKey: ["ship-weight-workshops"],
    queryFn: fetchShipWeightWorkshops,
  });
}

/** Bảng giá ship theo cân của 1 xưởng (lazy: chỉ chạy khi đã chọn xưởng). */
export function useShipWeightTable(workshopKey: string, date: string) {
  return useQuery({
    queryKey: ["ship-weight-table", workshopKey, date],
    queryFn: () => fetchShipWeightTable(workshopKey, date),
    enabled: workshopKey !== "",
    placeholderData: keepPreviousData,
  });
}

/** Import file giá ship theo cân — xong thì nạp lại danh sách xưởng + bảng đang xem. */
export function useSubmitShipWeightImport() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (vars: { file: File; workshopKey: string; applyFrom: string; applyTo?: string }) =>
      submitShipWeightImport(vars.file, vars.workshopKey, vars.applyFrom, vars.applyTo),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["ship-weight-workshops"] });
      void queryClient.invalidateQueries({ queryKey: ["ship-weight-table"] });
    },
  });
}

/** Lịch sử import giá ship theo cân. */
export function useShipImportHistory(
  page: number,
  size: number,
  from: string,
  to: string,
  q: string,
) {
  return useQuery({
    queryKey: ["ship-weight-history", page, size, from, to, q],
    queryFn: () => fetchShipImportHistory(page, size, from, to, q),
    placeholderData: keepPreviousData,
  });
}

/** Thu hồi 1 lần import — nạp lại lịch sử + bảng giá đang xem (đợt có thể đổi). */
export function useRevokeShipImport() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => revokeShipImport(id),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["ship-weight-history"] });
      void queryClient.invalidateQueries({ queryKey: ["ship-weight-table"] });
      void queryClient.invalidateQueries({ queryKey: ["ship-weight-workshops"] });
    },
  });
}
