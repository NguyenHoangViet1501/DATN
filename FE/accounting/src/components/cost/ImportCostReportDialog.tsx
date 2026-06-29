"use client";

import { useQueryClient } from "@tanstack/react-query";
import { type ReactNode, useEffect, useState } from "react";
import { Button } from "@/components/ui/Button";
import {
  useCostReportImportJob,
  useSubmitCostReportImport,
} from "@/features/cost/hooks/use-cost-import";
import { authErrorMessage } from "@/features/auth/api/auth-api";

interface Props {
  open: boolean;
  onClose: () => void;
}

export function ImportCostReportDialog({ open, onClose }: Props) {
  const queryClient = useQueryClient();
  const [file, setFile] = useState<File | null>(null);
  const [workshopFile, setWorkshopFile] = useState<File | null>(null);
  const [jobId, setJobId] = useState<string | null>(null);

  const submit = useSubmitCostReportImport();
  const jobQuery = useCostReportImportJob(jobId);
  const job = jobQuery.data;
  const running = job?.status === "PENDING" || job?.status === "RUNNING" || submit.isPending;

  // Import xong → refresh danh sách lịch sử import.
  useEffect(() => {
    if (job?.status === "SUCCEEDED") {
      void queryClient.invalidateQueries({ queryKey: ["cost-import-history"] });
    }
  }, [job?.status, queryClient]);

  if (!open) {
    return null;
  }

  const reset = () => {
    setFile(null);
    setWorkshopFile(null);
    setJobId(null);
    submit.reset();
  };
  const close = () => {
    if (running) {
      return;
    }
    reset();
    onClose();
  };
  const start = () => {
    if (!file) {
      return;
    }
    submit.mutate({ file, workshopFile }, { onSuccess: (j) => setJobId(j.jobId) });
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
      <div className="w-full max-w-lg rounded-lg bg-white p-6 shadow-xl">
        <div className="mb-4 flex items-center justify-between">
          <h2 className="text-lg font-bold text-brand-navy">Import giá vốn</h2>
          <button
            type="button"
            aria-label="Đóng"
            onClick={close}
            disabled={running}
            className="rounded p-1 text-zinc-500 hover:bg-zinc-100 disabled:opacity-40"
          >
            ✕
          </button>
        </div>

        {!jobId ? (
          <div className="flex flex-col gap-4">
            <p className="text-sm text-zinc-500">
              Chọn file CSV report. Hệ thống nạp nền và chỉ lưu các cột giá vốn: S_ORDER_ID,
              PACKAGE_ID, BURGER_SKU, SUP_SKU, SUP_COST, SUP_SHIPPING_FEE.
            </p>
            <FileField id="cost-report-file" label="Tệp report" required onChange={setFile} />
            <FileField
              id="cost-workshop-file"
              label="Tệp xưởng (template)"
              hint="Tùy chọn — khớp theo PackageID"
              onChange={setWorkshopFile}
            />
            {submit.isError ? (
              <p className="text-sm text-red-600">{authErrorMessage(submit.error)}</p>
            ) : null}
            <div className="flex justify-end gap-2">
              <SecondaryButton onClick={close}>Huỷ</SecondaryButton>
              <Button onClick={start} loading={submit.isPending} disabled={!file}>
                Tải lên &amp; import
              </Button>
            </div>
          </div>
        ) : running || !job ? (
          <p className="text-sm text-zinc-600">Đang xử lý import... (tự cập nhật)</p>
        ) : job.status === "FAILED" ? (
          <div className="flex flex-col gap-3">
            <div className="rounded-md bg-red-50 p-3 text-sm text-red-700">
              Import thất bại: {job.errorMessage ?? "Lỗi không rõ"}
            </div>
            <div className="flex justify-end gap-2">
              <SecondaryButton onClick={reset}>Thử file khác</SecondaryButton>
              <Button onClick={close}>Đóng</Button>
            </div>
          </div>
        ) : (
          <ResultSummary job={job} onAgain={reset} onClose={close} />
        )}
      </div>
    </div>
  );
}

function ResultSummary({
  job,
  onAgain,
  onClose,
}: {
  job: NonNullable<ReturnType<typeof useCostReportImportJob>["data"]>;
  onAgain: () => void;
  onClose: () => void;
}) {
  return (
    <div className="flex flex-col gap-3">
      <div className="rounded-md bg-green-50 p-3 text-sm text-green-700">
        Import thành công file <b>{job.sourceFile}</b>.
      </div>
      <dl className="grid grid-cols-2 gap-x-4 gap-y-1 text-sm">
        <Stat label="Dòng xử lý" value={job.rowsTotal} />
        <Stat label="Dòng đã lưu" value={job.rowsImported} />
        <Stat label="Dòng bỏ qua" value={job.rowsSkipped} />
      </dl>
      {job.workshopMatched != null ? (
        job.workshopMatched === 0 ? (
          <div className="rounded-md bg-amber-50 p-3 text-sm text-amber-700">
            File xưởng không khớp PackageID nào ({job.workshopUnmatched ?? 0}/
            {job.workshopTotal ?? 0} dòng không khớp). Kiểm tra lại đúng file chưa.
          </div>
        ) : (
          <div className="rounded-md bg-emerald-50 p-3 text-sm text-emerald-700">
            File xưởng: khớp {job.workshopMatched}/{job.workshopTotal ?? 0} dòng (không khớp{" "}
            {job.workshopUnmatched ?? 0}).
          </div>
        )
      ) : null}
      {job.workshopConflicts ? (
        <div className="rounded-md border border-amber-300 bg-amber-50 p-3 text-xs text-amber-800">
          <p className="font-semibold">
            ⚠ PackageID đã được đối soát với 1 invoice khác trước đó ({job.workshopConflicts.split("\n").length} dòng):
          </p>
          <ul className="mt-1 max-h-40 list-disc overflow-y-auto pl-5">
            {job.workshopConflicts.split("\n").map((line, i) => (
              <li key={i}>{line}</li>
            ))}
          </ul>
        </div>
      ) : null}
      {job.skippedReasons ? (
        <details className="rounded-md border border-zinc-200 text-xs">
          <summary className="cursor-pointer px-3 py-2 text-zinc-600">Chi tiết dòng bỏ qua</summary>
          <pre className="max-h-40 overflow-y-auto whitespace-pre-wrap px-3 pb-2 text-zinc-500">
            {job.skippedReasons}
          </pre>
        </details>
      ) : null}
      <div className="flex justify-end gap-2">
        <SecondaryButton onClick={onAgain}>Import file khác</SecondaryButton>
        <Button onClick={onClose}>Xong</Button>
      </div>
    </div>
  );
}

function Stat({ label, value }: { label: string; value: number }) {
  return (
    <>
      <dt className="text-zinc-500">{label}</dt>
      <dd className="text-right font-medium text-brand-navy">{value}</dd>
    </>
  );
}

function FileField({
  id,
  label,
  hint,
  required,
  onChange,
}: {
  id: string;
  label: string;
  hint?: string;
  required?: boolean;
  onChange: (file: File | null) => void;
}) {
  return (
    <div className="flex flex-col gap-1.5">
      <label htmlFor={id} className="text-sm font-medium text-brand-navy">
        {label}
        {required ? <span className="text-red-600"> *</span> : null}
        {hint ? <span className="ml-2 font-normal text-zinc-500">({hint})</span> : null}
      </label>
      <input
        id={id}
        type="file"
        accept=".csv,text/csv,.xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        onChange={(e) => onChange(e.target.files?.[0] ?? null)}
        className="block w-full text-sm file:mr-3 file:rounded-md file:border-0 file:bg-brand/10 file:px-3 file:py-2 file:text-brand"
      />
    </div>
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
