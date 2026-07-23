"use client";

import { type ReactNode, useMemo, useState } from "react";
import { ApiError } from "@/lib/api/client";
import {
  useCancelSaleReportJob,
  useExportSaleReport,
  useSaleReportJob,
  useSaleReportResult,
  useSubmitPackageSaleReportJob,
  useSubmitSaleReportJob,
} from "@/features/sale-report/hooks/use-sale-report";
import { useToastStore } from "@/stores/toast-store";

const PAGE_SIZE = 100;

export default function SaleReportPage() {
  const [mode, setMode] = useState<"DATE_RANGE" | "PACKAGE_IDS">("DATE_RANGE");
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const [packageFile, setPackageFile] = useState<File | null>(null);
  const [jobId, setJobId] = useState<string | null>(null);
  const [page, setPage] = useState(0);

  const submitDateJob = useSubmitSaleReportJob();
  const submitPackageJob = useSubmitPackageSaleReportJob();
  const job = useSaleReportJob(jobId);
  const status = job.data?.status ?? null;
  const result = useSaleReportResult(jobId, status === "SUCCEEDED");
  const exportCsv = useExportSaleReport();
  const cancelJob = useCancelSaleReportJob();
  const showToast = useToastStore((s) => s.show);

  const data = result.data;
  const rows = data?.rows ?? [];
  const totalPages = Math.max(1, Math.ceil(rows.length / PAGE_SIZE));
  const pageRows = useMemo(
    () => rows.slice(page * PAGE_SIZE, page * PAGE_SIZE + PAGE_SIZE),
    [rows, page],
  );

  const canApplyDate = from !== "" && to !== "" && from <= to;
  const canApplyPackage = packageFile !== null;
  // Job coi như "đang chạy" từ lúc submit tới khi CÓ trạng thái kết thúc (SUCCEEDED/FAILED/CANCELLED).
  const jobFinished =
    status === "SUCCEEDED" || status === "FAILED" || status === "CANCELLED";
  const isSubmitting = submitDateJob.isPending || submitPackageJob.isPending;
  const jobRunning = isSubmitting || (jobId !== null && !jobFinished);
  const canCancel = jobId !== null && !jobFinished && !isSubmitting;
  const exporting = exportCsv.isPending;
  const hasReport = status === "SUCCEEDED" && !result.isFetching && rows.length > 0;
  const canExport = hasReport && !exporting && !jobRunning;

  const handleApplyDate = () => {
    if (!canApplyDate || jobRunning || exporting) return;
    submitDateJob.mutate(
      { from, to },
      {
        onSuccess: (j) => {
          setJobId(j.jobId);
          setPage(0);
        },
        onError: () => showToast("Không tạo được job. Vui lòng thử lại.", "error"),
      },
    );
  };

  const handleApplyPackage = () => {
    if (!packageFile || jobRunning || exporting) return;
    submitPackageJob.mutate(packageFile, {
      onSuccess: (j) => {
        setJobId(j.jobId);
        setPage(0);
      },
      onError: (err) => {
        const msg = err instanceof Error ? err.message : "Không đọc được file Package ID. Vui lòng thử lại.";
        showToast(msg, "error");
      },
    });
  };

  const handleCancel = () => {
    if (jobId === null || !canCancel) return;
    cancelJob.mutate(jobId, {
      onSuccess: () => showToast("Đã hủy job.", "success"),
      onError: () => showToast("Không hủy được. Vui lòng thử lại.", "error"),
    });
  };

  const handleExport = () => {
    if (!canExport || jobId === null) return;
    const defaultName =
      job.data?.queryType === "PACKAGE_IDS"
        ? `sale-report_packages_${job.data.packageCount}.csv`
        : `sale-report_${from}_${to}.csv`;
    exportCsv.mutate(
      { jobId, filename: defaultName },
      {
        onError: () => showToast("Không xuất được CSV. Vui lòng thử lại.", "error"),
        onSuccess: (r) => {
          if (!r.exported) showToast("Không có dữ liệu để xuất.", "error");
        },
      },
    );
  };

  return (
    <div className="flex flex-col gap-4">
      <div className="flex items-start justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold text-brand-navy">Sale report</h1>
          <p className="mt-1 text-sm text-zinc-500">
            Lấy trực tiếp từ Oracle theo khoảng ngày hoặc file danh sách Package ID (Excel/CSV).
            Query chạy nền async.
            {status === "SUCCEEDED" && data ? <> · {rows.length} dòng</> : null}
          </p>
        </div>
        <div className="flex shrink-0 items-center gap-2">
          {canCancel ? (
            <button
              type="button"
              onClick={handleCancel}
              disabled={cancelJob.isPending}
              className="rounded-md border border-zinc-300 bg-white px-3 py-2 text-sm font-medium text-zinc-700 transition-colors hover:bg-zinc-100 disabled:cursor-not-allowed disabled:opacity-50"
            >
              {cancelJob.isPending ? "Đang hủy..." : "✕ Hủy"}
            </button>
          ) : null}
          <button
            type="button"
            onClick={handleExport}
            disabled={!canExport}
            title={hasReport ? undefined : "Cần có báo cáo hiển thị trước khi xuất CSV"}
            className="rounded-md border border-red-300 bg-red-50 px-3 py-2 text-sm font-medium text-red-700 transition-colors hover:bg-red-100 disabled:cursor-not-allowed disabled:opacity-50"
          >
            {exporting ? "Đang xuất..." : "Xuất CSV"}
          </button>
        </div>
      </div>

      {/* Mode tabs */}
      <div className="flex border-b border-zinc-200">
        <button
          type="button"
          onClick={() => setMode("DATE_RANGE")}
          className={`border-b-2 px-4 py-2.5 text-sm font-medium transition-colors ${
            mode === "DATE_RANGE"
              ? "border-brand text-brand font-semibold"
              : "border-transparent text-zinc-500 hover:text-zinc-700"
          }`}
        >
          Theo khoảng ngày
        </button>
        <button
          type="button"
          onClick={() => setMode("PACKAGE_IDS")}
          className={`border-b-2 px-4 py-2.5 text-sm font-medium transition-colors ${
            mode === "PACKAGE_IDS"
              ? "border-brand text-brand font-semibold"
              : "border-transparent text-zinc-500 hover:text-zinc-700"
          }`}
        >
          Theo Package ID (File Excel)
        </button>
      </div>

      {mode === "DATE_RANGE" ? (
        <div key="date-mode" className="flex flex-wrap items-end gap-3">
          <Field label="Từ ngày">
            <input
              type="date"
              value={from}
              max={to || undefined}
              onChange={(e) => setFrom(e.target.value)}
              className="rounded-md border border-zinc-300 px-3 py-2 text-sm focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
            />
          </Field>
          <Field label="Đến ngày">
            <input
              type="date"
              value={to}
              min={from || undefined}
              onChange={(e) => setTo(e.target.value)}
              className="rounded-md border border-zinc-300 px-3 py-2 text-sm focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
            />
          </Field>
          <button
            type="button"
            onClick={handleApplyDate}
            disabled={!canApplyDate || jobRunning || exporting}
            className="rounded-md bg-brand px-4 py-2 text-sm font-medium text-white transition-colors hover:bg-brand-dark disabled:cursor-not-allowed disabled:opacity-50"
          >
            {jobRunning ? "Đang chạy..." : "Xem báo cáo"}
          </button>
        </div>
      ) : (
        <div key="package-mode" className="flex flex-wrap items-end gap-3">
          <Field label="File danh sách Package ID (.xlsx, .xls, .csv)">
            <input
              type="file"
              accept=".xlsx,.xls,.csv"
              onChange={(e) => setPackageFile(e.target.files?.[0] ?? null)}
              className="block text-sm text-zinc-600 file:mr-3 file:rounded-md file:border-0 file:bg-zinc-100 file:px-3 file:py-2 file:text-sm file:font-medium file:text-zinc-700 hover:file:bg-zinc-200"
            />
          </Field>
          <button
            type="button"
            onClick={handleApplyPackage}
            disabled={!canApplyPackage || jobRunning || exporting}
            className="rounded-md bg-brand px-4 py-2 text-sm font-medium text-white transition-colors hover:bg-brand-dark disabled:cursor-not-allowed disabled:opacity-50"
          >
            {jobRunning ? "Đang chạy..." : "Lấy báo cáo"}
          </button>
        </div>
      )}

      {data?.truncated ? (
        <p className="rounded-md border border-amber-300 bg-amber-50 p-3 text-sm text-amber-800">
          Kết quả đã bị giới hạn {rows.length} dòng.
        </p>
      ) : null}

      {jobId === null ? (
        <p className="text-sm text-zinc-500">
          {mode === "DATE_RANGE"
            ? 'Chọn khoảng ngày rồi bấm "Xem báo cáo".'
            : 'Chọn file Excel (ví dụ template(2).xlsx) rồi bấm "Lấy báo cáo".'}
        </p>
      ) : jobRunning ? (
        <p className="text-sm text-zinc-500">
          Đang chạy query Oracle trên nền (có thể mất vài phút, bạn cứ chờ)...
        </p>
      ) : status === "CANCELLED" ? (
        <p className="rounded-md border border-zinc-300 bg-zinc-50 p-3 text-sm text-zinc-600">
          Đã hủy job. Chọn khoảng ngày rồi bấm "Xem báo cáo" để chạy lại.
        </p>
      ) : status === "FAILED" ? (
        <ErrorBox
          message={job.data?.errorMessage ?? "Query Sale report thất bại."}
          onRetry={mode === "DATE_RANGE" ? handleApplyDate : handleApplyPackage}
        />
      ) : job.isError ? (
        <ErrorBox message={describeError(job.error)} onRetry={() => void job.refetch()} />
      ) : status === "SUCCEEDED" && result.isFetching ? (
        <p className="text-sm text-zinc-500">Đang tải kết quả...</p>
      ) : status === "SUCCEEDED" && result.isError ? (
        <ErrorBox message={describeError(result.error)} onRetry={() => void result.refetch()} />
      ) : status === "SUCCEEDED" && rows.length === 0 ? (
        <p className="text-sm text-zinc-500">Không có dòng nào trong khoảng ngày đã chọn.</p>
      ) : status === "SUCCEEDED" && data ? (
        <>
          <div className="max-h-[70vh] overflow-auto rounded-md border border-zinc-200">
            <table className="border-separate border-spacing-0 text-xs">
              <thead>
                <tr>
                  {data.headers.map((h) => (
                    <th
                      key={h}
                      className="sticky top-0 z-10 whitespace-nowrap border-r border-b border-zinc-300 bg-zinc-100 px-3 py-2 text-left font-semibold"
                    >
                      {h}
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {pageRows.map((row, rIdx) => (
                  <tr key={page * PAGE_SIZE + rIdx} className="hover:bg-zinc-50/60">
                    {row.map((cell, cIdx) => (
                      <td
                        key={data.headers[cIdx] ?? cIdx}
                        className="whitespace-nowrap border-r border-b border-zinc-100 bg-white px-3 py-1.5 text-zinc-700"
                        title={cell}
                      >
                        {cell === "" ? "—" : cell}
                      </td>
                    ))}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <div className="flex items-center justify-between text-sm text-zinc-600">
            <span>
              Trang {page + 1} / {totalPages} · {rows.length} dòng
            </span>
            <div className="flex gap-2">
              <PageButton onClick={() => setPage(page - 1)} disabled={page <= 0}>
                ← Trước
              </PageButton>
              <PageButton onClick={() => setPage(page + 1)} disabled={page + 1 >= totalPages}>
                Sau →
              </PageButton>
            </div>
          </div>
        </>
      ) : null}
    </div>
  );
}

function ErrorBox({ message, onRetry }: { message: string; onRetry: () => void }) {
  return (
    <div className="flex flex-col items-start gap-2 rounded-md bg-red-50 p-4 text-sm text-red-700">
      <span>{message}</span>
      <button
        type="button"
        onClick={onRetry}
        className="rounded-md border border-zinc-300 px-3 py-1.5 font-medium text-zinc-700 hover:bg-zinc-100"
      >
        Thử lại
      </button>
    </div>
  );
}

/** Thông báo lỗi thân thiện; 503 = Oracle chưa cấu hình/không phản hồi. */
function describeError(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.status === 503) {
      return "Chưa kết nối được Oracle (chưa cấu hình hoặc query thất bại). Liên hệ admin.";
    }
    return `Không tải được Sale report (mã ${error.status}). Vui lòng thử lại.`;
  }
  return "Không tải được Sale report. Vui lòng thử lại.";
}

function Field({ label, children }: { label: string; children: ReactNode }) {
  return (
    <label className="flex flex-col gap-1 text-xs font-medium text-zinc-500">
      {label}
      {children}
    </label>
  );
}

function PageButton({
  children,
  onClick,
  disabled,
}: {
  children: ReactNode;
  onClick: () => void;
  disabled: boolean;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      disabled={disabled}
      className="rounded-md border border-zinc-300 px-3 py-1.5 font-medium text-zinc-700 transition-colors hover:bg-zinc-100 disabled:cursor-not-allowed disabled:opacity-50"
    >
      {children}
    </button>
  );
}
