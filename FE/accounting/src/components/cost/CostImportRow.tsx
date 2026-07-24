"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import {
  useRenameCostImport,
  useSetCostImportCompleted,
} from "@/features/cost/hooks/use-cost-import";
import type { CostImportJob, CostImportStatus } from "@/features/cost/schemas/cost-import-schema";
import { useToastStore } from "@/stores/toast-store";
import {
  Check,
  CheckCircle2,
  Eye,
  FileSpreadsheet,
  Pencil,
  RotateCcw,
  X,
} from "lucide-react";
import { Button } from "@/components/ui/Button";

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

const STATUS_BADGE: Record<CostImportStatus, { label: string; cls: string }> = {
  SUCCEEDED: { label: "Thành công", cls: "bg-emerald-50 text-emerald-700 border border-emerald-200" },
  FAILED: { label: "Thất bại", cls: "bg-red-50 text-red-700 border border-red-200" },
  RUNNING: { label: "Đang chạy", cls: "bg-amber-50 text-amber-700 border border-amber-200" },
  PENDING: { label: "Chờ xử lý", cls: "bg-zinc-100 text-zinc-600 border border-zinc-200" },
};

// Số PACKAGE theo trạng thái đối soát (chip nền màu; chỉ hiện loại có count > 0).
const RECON_COUNT_META: { key: string; label: string; cls: string }[] = [
  { key: "MATCHED", label: "khớp", cls: "bg-emerald-50 text-emerald-700 border border-emerald-200" },
  { key: "MISMATCH", label: "lệch", cls: "bg-red-50 text-red-700 font-semibold border border-red-200" },
  { key: "NO_INFO", label: "chưa có TT", cls: "bg-zinc-100 text-zinc-600 border border-zinc-200" },
];

/** Chip thống kê số package theo trạng thái đối soát (nền màu như badge). Rỗng → không hiện. */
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

/** 1 dòng lịch sử import giá vốn: tóm tắt + nút "Xem" + đánh dấu hoàn thành / đưa lại. */
export function CostImportRow({ job }: { job: CostImportJob }) {
  const router = useRouter();
  const badge = STATUS_BADGE[job.status];
  const canView = job.status === "SUCCEEDED" && job.jobId != null;
  const setCompleted = useSetCostImportCompleted();
  const rename = useRenameCostImport();
  const showToast = useToastStore((s) => s.show);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [editing, setEditing] = useState(false);
  const [nameDraft, setNameDraft] = useState(job.sourceFile ?? "");
  const busy = setCompleted.isPending;

  const startEdit = () => {
    setNameDraft(job.sourceFile ?? "");
    setEditing(true);
  };
  const saveName = () => {
    const name = nameDraft.trim();
    if (job.jobId == null || name === "" || name === job.sourceFile) {
      setEditing(false);
      return;
    }
    rename.mutate(
      { jobId: job.jobId, name },
      {
        onSuccess: () => {
          setEditing(false);
          showToast("Đã đổi tên.", "success");
        },
        onError: () => showToast("Đổi tên thất bại.", "error"),
      },
    );
  };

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
            {editing ? (
              <div className="flex items-center gap-1.5 flex-1 max-w-md">
                <input
                  autoFocus
                  value={nameDraft}
                  onChange={(e) => setNameDraft(e.target.value)}
                  onKeyDown={(e) => {
                    if (e.key === "Enter") saveName();
                    if (e.key === "Escape") setEditing(false);
                  }}
                  disabled={rename.isPending}
                  className="min-w-0 flex-1 rounded-md border border-slate-400 bg-white px-2.5 py-1 text-sm text-zinc-800 focus:outline-none"
                />
                <button
                  type="button"
                  onClick={saveName}
                  disabled={rename.isPending}
                  className="shrink-0 rounded-md border border-emerald-300 bg-emerald-50 p-1.5 text-emerald-700 hover:bg-emerald-100 disabled:opacity-40"
                  title="Lưu"
                >
                  <Check className="h-3.5 w-3.5" />
                </button>
                <button
                  type="button"
                  onClick={() => setEditing(false)}
                  disabled={rename.isPending}
                  className="shrink-0 rounded-md border border-zinc-300 bg-white p-1.5 text-zinc-600 hover:bg-zinc-100 disabled:opacity-40"
                  title="Huỷ"
                >
                  <X className="h-3.5 w-3.5" />
                </button>
              </div>
            ) : (
              <>
                <span className="truncate font-semibold text-slate-900 text-sm">
                  {job.sourceFile ?? "(không tên)"}
                </span>
                <button
                  type="button"
                  onClick={startEdit}
                  title="Đổi tên"
                  className="shrink-0 rounded p-1 text-zinc-400 hover:bg-zinc-100 hover:text-zinc-700 transition-colors"
                >
                  <Pencil className="h-3.5 w-3.5" />
                </button>
                <span className={`shrink-0 rounded-full px-2.5 py-0.5 text-xs font-semibold ${badge.cls}`}>
                  {badge.label}
                </span>
              </>
            )}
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
          onClick={() => router.push(`/dashboard/cost/import-report/${job.jobId}`)}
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
