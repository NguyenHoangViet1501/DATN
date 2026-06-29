"use client";

import { useState } from "react";
import { ReconcileResult } from "@/components/revenue/ReconcileResult";
import { Button } from "@/components/ui/Button";
import { useImportAndReconcile } from "@/features/revenue/hooks/use-reconciliation";
import { authErrorMessage } from "@/features/auth/api/auth-api";

export default function ReconcilePage() {
  const [file, setFile] = useState<File | null>(null);
  const recon = useImportAndReconcile();

  return (
    <div className="flex flex-col gap-4">
      <div>
        <h1 className="text-xl font-bold text-brand-navy">Đối soát nhanh (import + đối soát)</h1>
        <p className="mt-1 text-sm text-zinc-500">
          Chọn file Sale report CSV → hệ thống lưu rồi đối soát ngay: so <b>seller paid (report)</b> với{" "}
          <b>self total (tự tính từ bảng giá)</b> theo từng order, chỉ rõ lệch ở đâu.
        </p>
      </div>

      <div className="flex flex-wrap items-center gap-3 rounded-md border border-zinc-200 bg-white p-4">
        <input
          type="file"
          accept=".csv,text/csv"
          onChange={(e) => setFile(e.target.files?.[0] ?? null)}
          className="block text-sm file:mr-3 file:rounded-md file:border-0 file:bg-brand/10 file:px-3 file:py-2 file:text-brand"
        />
        <Button
          onClick={() => file && recon.mutate(file)}
          loading={recon.isPending}
          disabled={!file}
        >
          Import &amp; đối soát
        </Button>
        {recon.isError ? (
          <span className="text-sm text-red-600">{authErrorMessage(recon.error)}</span>
        ) : null}
      </div>

      {recon.isPending ? (
        <p className="text-sm text-zinc-500">Đang import &amp; đối soát...</p>
      ) : recon.data ? (
        <ReconcileResult data={recon.data} />
      ) : (
        <p className="text-sm text-zinc-500">Chưa có kết quả — chọn file và bấm “Import &amp; đối soát”.</p>
      )}
    </div>
  );
}
