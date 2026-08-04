import { useMutation, useQuery } from "@tanstack/react-query";
import {
  fetchOracleTags,
  previewOracleProductUpdate,
  submitOracleProductUpdate,
  type OracleUpdateParams,
} from "../api/product-oracle-update-api";

/** Danh sách tag (xưởng) từ Oracle cho dropdown. Chỉ fetch khi {@code enabled} (mở dialog). */
export function useOracleTags(enabled: boolean) {
  return useQuery({
    queryKey: ["oracle-product-tags"],
    queryFn: fetchOracleTags,
    enabled,
    staleTime: 5 * 60_000,
    retry: false,
  });
}

/** Xem trước query Oracle theo shortcode + tag (đồng bộ, không poll). */
export function usePreviewOracleProductUpdate() {
  return useMutation({
    mutationFn: (params: OracleUpdateParams) => previewOracleProductUpdate(params),
  });
}

/** Xác nhận → tạo job tự động cập nhật (BE query lại Oracle); component giữ jobId rồi poll. */
export function useSubmitOracleProductUpdate() {
  return useMutation({
    mutationFn: (params: OracleUpdateParams) => submitOracleProductUpdate(params),
  });
}
