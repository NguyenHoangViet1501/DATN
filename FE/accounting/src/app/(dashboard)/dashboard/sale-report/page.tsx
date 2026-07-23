"use client";

import { useMemo, useState } from "react";
import { AlertTriangle, Download, FileBarChart, XCircle } from "lucide-react";
import { SaleReportFilterBar } from "@/components/sale-report/SaleReportFilterBar";
import { SaleReportTable } from "@/components/sale-report/SaleReportTable";
import { SaleReportTabs } from "@/components/sale-report/SaleReportTabs";
import { Button } from "@/components/ui/Button";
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
    <div className="flex flex-col gap-5">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <div className="flex items-center gap-2">
            <h1 className="text-2xl font-bold tracking-tight text-brand-navy">Sale Report</h1>
            {status === "SUCCEEDED" && data ? (
              <span className="inline-flex items-center gap-1 rounded-full bg-orange-50 px-2.5 py-0.5 text-xs font-semibold text-brand border border-orange-200">
                <FileBarChart className="h-3.5 w-3.5 text-brand" />
                {rows.length} dòng
              </span>
            ) : null}
          </div>
          <p className="mt-1 text-sm text-zinc-500">
            Truy vấn dữ liệu doanh số trực tiếp từ Oracle theo khoảng ngày hoặc file Package ID (Excel/CSV).
          </p>
        </div>

        <div className="flex items-center gap-2 shrink-0">
          {canCancel ? (
            <Button
              variant="danger"
              leftIcon={<XCircle className="h-4 w-4" />}
              onClick={handleCancel}
              disabled={cancelJob.isPending}
            >
              {cancelJob.isPending ? "Đang hủy..." : "Hủy Job"}
            </Button>
          ) : null}

          <Button
            variant="primary"
            leftIcon={<Download className="h-4 w-4" />}
            onClick={handleExport}
            disabled={!canExport}
            loading={exporting}
          >
            {exporting ? "Đang xuất..." : "Xuất CSV"}
          </Button>
        </div>
      </div>

      <SaleReportTabs mode={mode} onSelectMode={setMode} />

      <SaleReportFilterBar
        mode={mode}
        from={from}
        onFromChange={setFrom}
        to={to}
        onToChange={setTo}
        packageFile={packageFile}
        onFileChange={setPackageFile}
        onApplyDate={handleApplyDate}
        onApplyPackage={handleApplyPackage}
        canApplyDate={canApplyDate}
        canApplyPackage={canApplyPackage}
        jobRunning={jobRunning}
        exporting={exporting}
      />

      {data?.truncated ? (
        <div className="flex items-center gap-2 rounded-xl border border-amber-200 bg-amber-50 p-3.5 text-xs font-medium text-amber-900 shadow-2xs">
          <AlertTriangle className="h-4 w-4 text-amber-600 shrink-0" />
          <span>Kết quả đã bị giới hạn <strong>{rows.length}</strong> dòng tối đa từ Oracle.</span>
        </div>
      ) : null}

      {jobId === null ? (
        <div className="flex h-32 flex-col items-center justify-center gap-1 rounded-xl border border-dashed border-zinc-200 p-6 text-center text-sm text-zinc-500">
          <p>
            {mode === "DATE_RANGE"
              ? 'Vui lòng chọn từ ngày - đến ngày rồi bấm "Xem báo cáo".'
              : 'Vui lòng chọn file Excel / CSV chứa Package ID rồi bấm "Lấy báo cáo".'}
          </p>
        </div>
      ) : jobRunning ? (
        <div className="flex h-32 items-center justify-center gap-3 rounded-xl border border-dashed border-brand/40 bg-orange-50/20 p-6 text-sm font-medium text-brand">
          <div className="h-4 w-4 animate-spin rounded-full border-2 border-brand border-t-transparent" />
          <span>Đang chạy truy vấn Oracle trên hệ thống (có thể mất 1-2 phút, bạn vui lòng đợi)...</span>
        </div>
      ) : status === "CANCELLED" ? (
        <div className="rounded-xl border border-zinc-200 bg-zinc-50 p-4 text-sm text-zinc-600">
          Đã hủy truy vấn job. Hãy chọn khoảng ngày hoặc file mới để thực hiện lại.
        </div>
      ) : status === "FAILED" ? (
        <ErrorBox
          message={job.data?.errorMessage ?? "Truy vấn Sale report thất bại."}
          onRetry={mode === "DATE_RANGE" ? handleApplyDate : handleApplyPackage}
        />
      ) : job.isError ? (
        <ErrorBox message={describeError(job.error)} onRetry={() => void job.refetch()} />
      ) : status === "SUCCEEDED" && result.isFetching ? (
        <div className="flex h-32 items-center justify-center text-sm text-zinc-500">
          Đang tải kết quả báo cáo...
        </div>
      ) : status === "SUCCEEDED" && result.isError ? (
        <ErrorBox message={describeError(result.error)} onRetry={() => void result.refetch()} />
      ) : status === "SUCCEEDED" && rows.length === 0 ? (
        <div className="flex h-32 flex-col items-center justify-center gap-1 rounded-xl border border-dashed border-zinc-200 p-6 text-center text-sm text-zinc-500">
          <p>Không tìm thấy dòng báo cáo nào trong điều kiện đã chọn.</p>
        </div>
      ) : status === "SUCCEEDED" && data ? (
        <SaleReportTable
          headers={data.headers}
          pageRows={pageRows}
          page={page}
          totalPages={totalPages}
          totalRows={rows.length}
          onPageChange={setPage}
        />
      ) : null}
    </div>
  );
}

function ErrorBox({ message, onRetry }: { message: string; onRetry: () => void }) {
  return (
    <div className="flex flex-col items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
      <span>{message}</span>
      <Button variant="outline" size="sm" onClick={onRetry}>
        Thử lại
      </Button>
    </div>
  );
}

function describeError(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.status === 503) {
      return "Chưa kết nối được hệ thống Oracle (chưa cấu hình hoặc kết nối thất bại). Vui lòng liên hệ admin.";
    }
    return `Không tải được Sale report (mã ${error.status}). Vui lòng thử lại.`;
  }
  return "Không tải được Sale report. Vui lòng thử lại.";
}
