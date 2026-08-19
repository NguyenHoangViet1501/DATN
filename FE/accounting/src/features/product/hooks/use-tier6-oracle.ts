import { useMutation, useQueryClient } from "@tanstack/react-query";
import {
  previewTier6OracleUpdate,
  submitTier6OracleUpdate,
  type Tier6OracleParams,
} from "../api/tier6-oracle-api";

/** Xem trước chênh lệch giá tier 6 giữa Oracle và hệ thống (đồng bộ, không poll). */
export function usePreviewTier6Oracle() {
  return useMutation({
    mutationFn: (params: Tier6OracleParams) => previewTier6OracleUpdate(params),
  });
}

/**
 * Xác nhận → tạo job nền; component giữ jobId rồi poll bằng {@code usePriceImportJob}. Lịch sử
 * import refresh ngay để thấy job mới; catalog refresh khi job xong (component tự gọi).
 */
export function useSubmitTier6Oracle() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (params: Tier6OracleParams) => submitTier6OracleUpdate(params),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["price-import-history"] });
    },
  });
}
