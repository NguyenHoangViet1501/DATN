"use client";

import { useRouter } from "next/navigation";
import type {
  SaleReportImportJob,
  SaleReportImportStatus,
} from "@/features/revenue/schemas/sale-report-import-schema";

const DATE_FMT = new Intl.DateTimeFormat("vi-VN", {
  dateStyle: "short",
  timeStyle: "short",
  timeZone: "Asia/Ho_Chi_Minh",
});

function formatDate(iso: string | null): string {
  if (!iso) {
    return "—";
  }
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? "—" : DATE_FMT.format(d);
}

const STATUS_BADGE: Record<SaleReportImportStatus, { label: string; cls: string }> = {
  SUCCEEDED: { label: "Thành công", cls: "bg-green-50 text-green-700" },
  FAILED: { label: "Thất bại", cls: "bg-red-50 text-red-700" },
  RUNNING: { label: "Đang chạy", cls: "bg-amber-50 text-amber-700" },
  PENDING: { label: "Chờ xử lý", cls: "bg-zinc-100 text-zinc-600" },
};

/** 1 dòng lịch sử import Sale report: tóm tắt + nút "Xem" → trang chi tiết dữ liệu đã lưu. */
export function SaleReportImportRow({ job }: { job: SaleReportImportJob }) {
  const router = useRouter();
  const badge = STATUS_BADGE[job.status];
  const canView = job.status === "SUCCEEDED" && job.jobId != null;

  return (
    <div className="flex items-center gap-3 rounded-md border border-zinc-200 bg-white px-4 py-3">
      <div className="min-w-0 flex-1">
        <div className="flex items-center gap-2">
          <span className="truncate font-medium text-brand-navy">
            {job.sourceFile ?? "(không tên)"}
          </span>
          <span className={`shrink-0 rounded px-2 py-0.5 text-xs font-medium ${badge.cls}`}>
            {badge.label}
          </span>
        </div>
        <p className="mt-0.5 text-xs text-zinc-500">
          {formatDate(job.createdAt)} ·{" "}
          <span className="text-zinc-600">
            {job.rowsTotal} dòng · {job.rowsImported} đã lưu · {job.rowsSkipped} bỏ qua
          </span>
          {job.status === "FAILED" && job.errorMessage ? (
            <span className="text-red-600"> · {job.errorMessage}</span>
          ) : null}
        </p>
      </div>
      <button
        type="button"
        disabled={!canView}
        onClick={() => router.push(`/dashboard/revenue/import-report/${job.jobId}`)}
        className="shrink-0 rounded-md border border-zinc-300 px-3 py-1.5 text-sm font-medium text-zinc-700 transition-colors hover:bg-zinc-100 disabled:cursor-not-allowed disabled:opacity-40"
      >
        Xem
      </button>
    </div>
  );
}
