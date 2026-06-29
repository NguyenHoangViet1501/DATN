import { useMutation } from "@tanstack/react-query";
import {
  previewOracleProductUpdate,
  submitOracleProductUpdate,
  type OracleUpdateParams,
} from "../api/product-oracle-update-api";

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
