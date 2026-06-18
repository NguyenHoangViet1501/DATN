"use client";

import { type ReactNode, useState } from "react";
import { Button } from "@/components/ui/Button";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import {
  useMergedImportJob,
  useSubmitMergedImport,
} from "@/features/merged-price/hooks/use-merged-price-import";

interface Props {
  open: boolean;
  onClose: () => void;
}

/**
 * Dialog nạp "giá đầy đủ" (MERGED) — ASYNC: upload file + date_version → BE trả job ngay, dialog
 * poll trạng thái (file lớn xử lý vài phút mà KHÔNG timeout/báo lỗi giả). date_version = ngày hiệu
 * lực: SKU đã có giá MERGED với ngày mới hơn sẽ không bị ghi đè.
 */
export function ImportMergedDialog({ open, onClose }: Props) {
  const [file, setFile] = useState<File | null>(null);
  const [dateVersion, setDateVersion] = useState("");
  const [jobId, setJobId] = useState<string | null>(null);

  const submit = useSubmitMergedImport();
  const jobQuery = useMergedImportJob(jobId);
  const job = jobQuery.data;
  const processing = jobId !== null && (job?.status === "PENDING" || job?.status === "RUNNING");

  if (!open) {
    return null;
  }

  const reset = () => {
    setFile(null);
    setDateVersion("");
    setJobId(null);
    submit.reset();
  };
  const close = () => {
    reset();
    onClose();
  };
  const start = () => {
    if (file && dateVersion) {
      submit.mutate({ file, dateVersion }, { onSuccess: (created) => setJobId(created.jobId) });
    }
  };

  const succeeded = job?.status === "SUCCEEDED";
  const failed = job?.status === "FAILED";

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
      <div className="w-full max-w-lg rounded-lg bg-white p-6 shadow-xl">
        <div className="mb-4 flex items-center justify-between">
          <h2 className="text-lg font-bold text-brand-navy">Import giá đầy đủ (MERGED)</h2>
          <button
            type="button"
            aria-label="Đóng"
            onClick={close}
            className="rounded p-1 text-zinc-500 hover:bg-zinc-100"
          >
            ✕
          </button>
        </div>

        {succeeded && job ? (
          <div className="flex flex-col gap-3">
            <div className="rounded-md bg-green-50 p-3 text-sm text-green-700">
              Đã nạp giá đầy đủ (date {job.dateVersion}).
            </div>
            <dl className="grid grid-cols-2 gap-x-4 gap-y-1 text-sm">
              <Stat label="Dòng đọc được" value={job.rowsTotal} />
              <Stat label="Variant gán giá" value={job.variantsPriced} />
              <Stat label="SKU tạo mới" value={job.variantsCreated} />
              <Stat label="Bỏ qua (file cũ hơn)" value={job.variantsSkippedOlder} />
              <Stat label="Dòng bỏ qua (thiếu SKU)" value={job.rowsSkipped} />
            </dl>
            <div className="flex justify-end gap-2">
              <SecondaryButton onClick={reset}>Import file khác</SecondaryButton>
              <Button onClick={close}>Xong</Button>
            </div>
          </div>
        ) : processing ? (
          <div className="flex flex-col gap-3">
            <div className="rounded-md bg-blue-50 p-3 text-sm text-blue-700">
              Đang xử lý nền… File lớn có thể mất vài phút. Bạn có thể đóng cửa sổ này — import vẫn
              chạy; bảng sẽ tự cập nhật khi xong.
            </div>
            <div className="flex justify-end">
              <SecondaryButton onClick={close}>Đóng</SecondaryButton>
            </div>
          </div>
        ) : (
          <div className="flex flex-col gap-4">
            <p className="text-sm text-zinc-500">
              Chọn file CSV giá đầy đủ (cột SKU + giá đã gộp). <b>date_version</b> = ngày hiệu lực:
              SKU đã có giá với ngày mới hơn sẽ không bị ghi đè.
            </p>
            <label className="flex flex-col gap-1 text-sm font-medium text-zinc-700">
              Ngày hiệu lực (date version)
              <input
                type="date"
                value={dateVersion}
                onChange={(e) => setDateVersion(e.target.value)}
                className="rounded-md border border-zinc-300 px-3 py-2 text-sm focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
              />
            </label>
            <input
              type="file"
              accept=".csv,text/csv"
              onChange={(e) => setFile(e.target.files?.[0] ?? null)}
              className="block w-full text-sm file:mr-3 file:rounded-md file:border-0 file:bg-brand/10 file:px-3 file:py-2 file:text-brand"
            />
            {failed && job ? (
              <p className="text-sm text-red-600">Import thất bại: {job.errorMessage}</p>
            ) : null}
            {submit.isError ? (
              <p className="text-sm text-red-600">{authErrorMessage(submit.error)}</p>
            ) : null}
            <div className="flex justify-end gap-2">
              <SecondaryButton onClick={close}>Huỷ</SecondaryButton>
              <Button onClick={start} loading={submit.isPending} disabled={!file || !dateVersion}>
                Tải lên &amp; nạp giá
              </Button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}

function Stat({ label, value }: { label: string; value: number | null }) {
  return (
    <>
      <dt className="text-zinc-500">{label}</dt>
      <dd className="text-right font-medium text-brand-navy">{value ?? "—"}</dd>
    </>
  );
}

function SecondaryButton({ children, onClick }: { children: ReactNode; onClick: () => void }) {
  return (
    <button
      type="button"
      onClick={onClick}
      className="rounded-md border border-zinc-300 px-3 py-1.5 text-sm font-medium text-zinc-700 hover:bg-zinc-100"
    >
      {children}
    </button>
  );
}
