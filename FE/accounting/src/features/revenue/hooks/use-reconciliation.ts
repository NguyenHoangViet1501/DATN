import { useMutation } from "@tanstack/react-query";
import { importAndReconcile } from "../api/reconciliation-api";

/** Upload file → import + đối soát 1 bước, trả kết quả ngay (không poll). */
export function useImportAndReconcile() {
  return useMutation({ mutationFn: (file: File) => importAndReconcile(file) });
}
