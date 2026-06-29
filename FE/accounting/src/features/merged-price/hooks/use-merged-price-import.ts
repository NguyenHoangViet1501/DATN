import { useEffect } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { fetchMergedImportJob, submitMergedImport } from "../api/merged-price-api";
import type { MergedImportJob } from "../schemas/merged-import-schema";

/** Gửi file import giá đầy đủ (async) → trả job PENDING. Dialog dùng jobId để poll. */
export function useSubmitMergedImport() {
  return useMutation({
    mutationFn: (vars: { file: File; dateVersion: string }) =>
      submitMergedImport(vars.file, vars.dateVersion),
  });
}

/**
 * Poll trạng thái job import mỗi 1.5s tới khi xong (SUCCEEDED/FAILED). {@code jobId} null = tắt poll.
 * Khi SUCCEEDED → làm mới catalog (tab Giá merge).
 */
export function useMergedImportJob(jobId: string | null) {
  const queryClient = useQueryClient();
  const query = useQuery({
    queryKey: ["merged-import-job", jobId],
    queryFn: () => fetchMergedImportJob(jobId as string),
    enabled: jobId !== null,
    refetchInterval: (q) => {
      const s = q.state.data?.status;
      return s === "SUCCEEDED" || s === "FAILED" ? false : 1500;
    },
  });

  const status = query.data?.status;
  useEffect(() => {
    if (status === "SUCCEEDED") {
      void queryClient.invalidateQueries({ queryKey: ["product-catalog"] });
    }
  }, [status, queryClient]);

  return query;
}

export type { MergedImportJob };
