"use client";

import { useQueryClient } from "@tanstack/react-query";
import { type ReactNode, useEffect, useState } from "react";
import { Button } from "@/components/ui/Button";
import {
  useCostReportImportJob,
  useSubmitMonthlyInvoiceImport,
} from "@/features/cost/hooks/use-cost-import";
import { authErrorMessage } from "@/features/auth/api/auth-api";

interface Props {
  open: boolean;
  onClose: () => void;
}

/** yyyy-MM của tháng TRƯỚC — kỳ invoice thường chốt cho tháng vừa xong. */
function defaultMonth(): string {
  const now = new Date();
  const prev = new Date(now.getFullYear(), now.getMonth() - 1, 1);
  return `${prev.getFullYear()}-${String(prev.getMonth() + 1).padStart(2, "0")}`;
}

/**
 * Import file report cho kỳ INVOICE THEO THÁNG. Cùng file report như đối soát giá vốn; khác duy nhất
 * một điểm: phải chọn THÁNG, và BE chỉ lưu đơn có ngày duyệt (D_ACCEPTED / "Date Accepted") trong tháng
 * đó — số dòng bị loại được báo lại ở phần kết quả.
 */
export function ImportMonthlyInvoiceDialog({ open, onClose }: Props) {
  const queryClient = useQueryClient();
  const [file, setFile] = useState<File | null>(null);
  const [month, setMonth] = useState(defaultMonth);
  const [jobId, setJobId] = useState<string | null>(null);

  const submit = useSubmitMonthlyInvoiceImport();
  const jobQuery = useCostReportImportJob(jobId);
  const job = jobQuery.data;
  const running = job?.status === "PENDING" || job?.status === "RUNNING" || submit.isPending;

  // Import xong → refresh danh sách kỳ theo tháng.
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
    if (!file || !month) {
      return;
    }
    submit.mutate({ file, month }, { onSuccess: (j) => setJobId(j.jobId) });
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
      <div className="w-full max-w-lg rounded-lg bg-white p-6 shadow-xl">
        <div className="mb-4 flex items-center justify-between">
          <h2 className="text-lg font-bold text-brand-navy">Import invoice theo tháng</h2>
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
              Chọn file report của cả tháng và tháng cần chốt hoá đơn. Hệ thống nạp nền và chỉ lưu
              đơn có <strong>ngày duyệt (D_ACCEPTED)</strong> trong tháng đã chọn.
            </p>
            <div className="flex flex-col gap-1.5">
              <label
                htmlFor="monthly-invoice-month"
                className="text-sm font-medium text-brand-navy"
              >
                Tháng<span className="text-red-600"> *</span>
              </label>
              <input
                id="monthly-invoice-month"
                type="month"
                value={month}
                onChange={(e) => setMonth(e.target.value)}
                className="w-44 rounded-md border border-zinc-300 px-3 py-2 text-sm text-slate-800 focus:border-brand focus:outline-none"
              />
            </div>
            <div className="flex flex-col gap-1.5">
              <label htmlFor="monthly-invoice-file" className="text-sm font-medium text-brand-navy">
                Tệp report<span className="text-red-600"> *</span>
              </label>
              <input
                id="monthly-invoice-file"
                type="file"
                accept=".csv,text/csv,.xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                onChange={(e) => setFile(e.target.files?.[0] ?? null)}
                className="block w-full text-sm file:mr-3 file:rounded-md file:border-0 file:bg-brand/10 file:px-3 file:py-2 file:text-brand"
              />
            </div>
            {submit.isError ? (
              <p className="text-sm text-red-600">{authErrorMessage(submit.error)}</p>
            ) : null}
            <div className="flex justify-end gap-2">
              <SecondaryButton onClick={close}>Huỷ</SecondaryButton>
              <Button onClick={start} loading={submit.isPending} disabled={!file || !month}>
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
          <div className="flex flex-col gap-3">
            <div className="rounded-md bg-green-50 p-3 text-sm text-green-700">
              Đã import file <b>{job.sourceFile}</b> cho tháng <b>{month}</b>.
            </div>
            <dl className="grid grid-cols-2 gap-x-4 gap-y-1 text-sm">
              <Stat label="Dòng xử lý" value={job.rowsTotal} />
              <Stat label="Dòng đã lưu" value={job.rowsImported} />
              <Stat label="Dòng bỏ qua (lỗi dữ liệu)" value={job.rowsSkipped} />
              <Stat label="Dòng loại vì ngoài tháng" value={job.rowsOutOfMonth} />
            </dl>
            {job.skippedReasons ? (
              <details className="rounded-md border border-zinc-200 text-xs">
                <summary className="cursor-pointer px-3 py-2 text-zinc-600">
                  Chi tiết dòng bỏ qua
                </summary>
                <pre className="max-h-40 overflow-y-auto whitespace-pre-wrap px-3 pb-2 text-zinc-500">
                  {job.skippedReasons}
                </pre>
              </details>
            ) : null}
            <p className="text-xs text-zinc-500">
              Bước tiếp theo: mở kỳ vừa import rồi bấm <strong>Fill hoá đơn</strong> để lấy số hoá
              đơn + số xưởng từ các lần đối soát giá vốn đã hoàn thành.
            </p>
            <div className="flex justify-end gap-2">
              <SecondaryButton onClick={reset}>Import file khác</SecondaryButton>
              <Button onClick={close}>Xong</Button>
            </div>
          </div>
        )}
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
