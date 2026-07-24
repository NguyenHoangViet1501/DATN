"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { CheckCircle2, Eye, FileSpreadsheet, RotateCcw } from "lucide-react";
import type {
  SaleReportImportJob,
  SaleReportImportStatus,
} from "@/features/revenue/schemas/sale-report-import-schema";
import { useSetImportCompleted } from "@/features/revenue/hooks/use-sale-report-import";
import { Button } from "@/components/ui/Button";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { useToastStore } from "@/stores/toast-store";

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
  SUCCEEDED: { label: "Thành công", cls: "bg-emerald-50 text-emerald-700 border border-emerald-200" },
  FAILED: { label: "Thất bại", cls: "bg-red-50 text-red-700 border border-red-200" },
  RUNNING: { label: "Đang chạy", cls: "bg-amber-50 text-amber-700 border border-amber-200" },
  PENDING: { label: "Chờ xử lý", cls: "bg-zinc-100 text-zinc-600 border border-zinc-200" },
};

// Số ĐƠN theo trạng thái đối soát (thứ tự cố định, chỉ hiện loại có count > 0).
const RECON_COUNT_META: { key: string; label: string; cls: string }[] = [
  { key: "MATCHED", label: "khớp", cls: "bg-emerald-50 text-emerald-700 border border-emerald-200" },
  { key: "MISMATCH", label: "lệch", cls: "bg-red-50 text-red-700 font-semibold border border-red-200" },
  { key: "MISSING_PRICE", label: "thiếu giá", cls: "bg-zinc-100 text-zinc-600 border border-zinc-200" },
  { key: "NO_PAYMENT", label: "chưa TT", cls: "bg-zinc-100 text-zinc-600 border border-zinc-200" },
];

/** Chip thống kê số đơn theo trạng thái đối soát (nền màu như badge). Rỗng → không hiện. */
function ReconCounts({ counts }: { counts: Record<string, number> }) {
  const shown = RECON_COUNT_META.filter((m) => (counts[m.key] ?? 0) > 0);
  if (shown.length === 0) {
    return null;
  }
  return (
    <div className="mt-1.5 flex flex-wrap gap-1.5">
      {shown.map((m) => (
        <span
          key={m.key}
          className={"inline-flex items-center rounded-md px-2 py-0.5 text-xs font-medium " + m.cls}
        >
          {counts[m.key]} {m.label}
        </span>
      ))}
    </div>
  );
}

/** 1 dòng lịch sử import Sale report: tóm tắt + nút "Xem" → trang chi tiết dữ liệu đã lưu. */
export function SaleReportImportRow({ job }: { job: SaleReportImportJob }) {
  const router = useRouter();
  const badge = STATUS_BADGE[job.status];
  const canView = job.status === "SUCCEEDED" && job.jobId != null;
  const setCompleted = useSetImportCompleted();
  const showToast = useToastStore((s) => s.show);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const busy = setCompleted.isPending;

  const confirmToggle = () => {
    if (job.jobId == null) {
      return;
    }
    const target = !job.completed; // true = hoàn thành, false = đưa lại
    setCompleted.mutate(
      { jobId: job.jobId, completed: target },
      {
        onSuccess: () => {
          setConfirmOpen(false);
          // Hook đã invalidate history → danh sách tự tải lại (job chuyển tab).
          showToast(
            target ? "Đã hoàn thành đối soát." : "Đã đưa lại tab CHƯA HOÀN THÀNH.",
            "success",
          );
        },
      },
    );
  };

  return (
    <>
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between rounded-xl border border-zinc-200/80 bg-white p-4 transition-all hover:border-zinc-300 hover:shadow-xs">
        <div className="min-w-0 flex-1">
          <div className="flex items-center gap-2">
            <FileSpreadsheet className="h-4 w-4 shrink-0 text-slate-500" />
            <span className="truncate font-semibold text-slate-900 text-sm">
              {job.sourceFile ?? "(không tên)"}
            </span>
            <span className={`shrink-0 rounded-full px-2.5 py-0.5 text-xs font-semibold ${badge.cls}`}>
              {badge.label}
            </span>
          </div>
          <p className="mt-1 text-xs text-zinc-500 flex items-center gap-1.5 flex-wrap">
            <span>{formatDate(job.createdAt)}</span>
            <span>·</span>
            <span className="text-zinc-600 font-mono">
              {job.rowsTotal} dòng ({job.rowsImported} đã lưu · {job.rowsSkipped} bỏ qua)
            </span>
            {job.status === "FAILED" && job.errorMessage ? (
              <>
                <span>·</span>
                <span className="text-red-600 font-medium">{job.errorMessage}</span>
              </>
            ) : null}
          </p>
          <ReconCounts counts={job.statusCounts} />
        </div>

        <Button
          variant="outline"
          size="md"
          leftIcon={<Eye className="h-4 w-4" />}
          disabled={!canView}
          onClick={() => router.push(`/dashboard/revenue/import-report/${job.jobId}`)}
          className="shrink-0"
        >
          Xem
        </Button>

        {job.completed ? (
          <Button
            variant="outline"
            size="md"
            leftIcon={<RotateCcw className="h-4 w-4 text-zinc-600" />}
            disabled={busy || job.jobId == null}
            onClick={() => setConfirmOpen(true)}
            title="Đưa lại tab CHƯA HOÀN THÀNH"
            className="shrink-0"
          >
            Đưa lại
          </Button>
        ) : (
          <Button
            variant="primary"
            size="md"
            leftIcon={<CheckCircle2 className="h-4 w-4 text-white" />}
            disabled={busy || !canView}
            onClick={() => setConfirmOpen(true)}
            title={
              canView
                ? "Đánh dấu đã hoàn thành đối soát"
                : "Chỉ hoàn thành được job import thành công"
            }
            className="shrink-0 bg-emerald-600 hover:bg-emerald-700 text-white font-medium border-0 focus-visible:ring-emerald-500"
          >
            Hoàn thành
          </Button>
        )}
      </div>

      <ConfirmDialog
        open={confirmOpen}
        title={job.completed ? "Đưa lại CHƯA HOÀN THÀNH" : "Hoàn thành đối soát"}
        message={
          job.completed
            ? `Đưa lần đối soát "${job.sourceFile ?? ""}" về tab CHƯA HOÀN THÀNH?`
            : `Đánh dấu lần đối soát "${job.sourceFile ?? ""}" ĐÃ HOÀN THÀNH? Nó sẽ chuyển sang tab đã hoàn thành.`
        }
        confirmLabel={job.completed ? "Đưa lại" : "Hoàn thành"}
        loading={busy}
        onConfirm={confirmToggle}
        onCancel={() => setConfirmOpen(false)}
      />
    </>
  );
}
