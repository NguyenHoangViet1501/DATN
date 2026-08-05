"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { ActionMenu, type ActionMenuItem } from "@/components/ui/ActionMenu";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { ReconCountChips, type ReconCountMeta } from "@/components/ui/ReconCountChips";
import { CostJobNameCell } from "@/components/cost/CostJobNameCell";
import {
  useDeleteCostImport,
  useSetCostImportCompleted,
} from "@/features/cost/hooks/use-cost-import";
import type { CostImportJob, CostImportStatus } from "@/features/cost/schemas/cost-import-schema";
import { useToastStore } from "@/stores/toast-store";
import { CheckCircle2, FileSpreadsheet, RotateCcw, Trash2 } from "lucide-react";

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

/** "2026-07-01" → "07/2026"; giá trị lạ thì giữ nguyên để không che mất dữ liệu sai. */
function monthLabel(isoDate: string): string {
  const [year, month] = isoDate.split("-");
  return year && month ? `${month}/${year}` : isoDate;
}

const STATUS_BADGE: Record<CostImportStatus, { label: string; cls: string }> = {
  SUCCEEDED: { label: "Thành công", cls: "bg-emerald-50 text-emerald-700 border border-emerald-200" },
  FAILED: { label: "Thất bại", cls: "bg-red-50 text-red-700 border border-red-200" },
  RUNNING: { label: "Đang chạy", cls: "bg-amber-50 text-amber-700 border border-amber-200" },
  PENDING: { label: "Chờ xử lý", cls: "bg-zinc-100 text-zinc-600 border border-zinc-200" },
};

// Số PACKAGE theo trạng thái đối soát (chip nền màu; chỉ hiện loại có count > 0).
const RECON_COUNT_META: readonly ReconCountMeta[] = [
  { key: "MATCHED", label: "khớp", cls: "bg-emerald-50 text-emerald-700 border border-emerald-200" },
  { key: "MISMATCH", label: "lệch", cls: "bg-red-50 text-red-700 font-semibold border border-red-200" },
  { key: "NO_INFO", label: "chưa có TT", cls: "bg-zinc-100 text-zinc-600 border border-zinc-200" },
];

/**
 * 1 dòng lịch sử import giá vốn. Bấm vào dòng = XEM chi tiết; các hành động phụ (hoàn thành / đưa lại
 * / xoá) gom trong menu 3 chấm bên phải; đổi tên tại chỗ qua {@link CostJobNameCell}.
 */
export function CostImportRow({ job }: { job: CostImportJob }) {
  const router = useRouter();
  const badge = STATUS_BADGE[job.status];
  const canView = job.status === "SUCCEEDED" && job.jobId != null;
  const setCompleted = useSetCostImportCompleted();
  const deleteImport = useDeleteCostImport();
  const showToast = useToastStore((s) => s.show);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [deleteOpen, setDeleteOpen] = useState(false);
  const busy = setCompleted.isPending;
  const deleting = deleteImport.isPending;

  const openDetail = () => {
    if (canView) {
      router.push(`/dashboard/cost/import-report/${job.jobId}`);
    }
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

  // Chỉ job CHƯA hoàn thành mới xoá được (BE cũng chặn) → xoá mềm, job biến mất khỏi danh sách.
  const confirmDelete = () => {
    if (job.jobId == null) {
      return;
    }
    deleteImport.mutate(job.jobId, {
      onSuccess: () => {
        setDeleteOpen(false);
        showToast("Đã xoá lần đối soát.", "success");
      },
      onError: (err) => {
        setDeleteOpen(false);
        showToast(err instanceof Error ? err.message : "Xoá lần đối soát thất bại.", "error");
      },
    });
  };

  // Job đã hoàn thành: đổi "Hoàn thành" → "Đưa lại" và BỎ mục xoá (BE trả 422 nếu cố xoá).
  const menuItems: ActionMenuItem[] = job.completed
    ? [
        {
          key: "reopen",
          label: "Đưa lại",
          icon: <RotateCcw className="h-4 w-4" />,
          onSelect: () => setConfirmOpen(true),
          disabled: busy || job.jobId == null,
        },
      ]
    : [
        {
          key: "complete",
          label: "Hoàn thành",
          icon: <CheckCircle2 className="h-4 w-4 text-emerald-600" />,
          onSelect: () => setConfirmOpen(true),
          disabled: busy || !canView,
          ...(canView ? {} : { title: "Chỉ hoàn thành được job import thành công" }),
        },
        {
          key: "delete",
          label: "Xoá",
          icon: <Trash2 className="h-4 w-4" />,
          onSelect: () => setDeleteOpen(true),
          disabled: deleting || job.jobId == null,
          danger: true,
        },
      ];

  return (
    <>
      <div
        onClick={openDetail}
        className={
          "flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between rounded-xl border border-zinc-200/80 bg-white p-4 transition-all hover:border-zinc-300 hover:shadow-xs " +
          (canView ? "cursor-pointer" : "")
        }
      >
        <div className="min-w-0 flex-1">
          <div className="flex items-center gap-2">
            <FileSpreadsheet className="h-4 w-4 shrink-0 text-slate-500" />
            <CostJobNameCell
              jobId={job.jobId}
              sourceFile={job.sourceFile}
              canView={canView}
              onOpenDetail={openDetail}
            />
            <span className={`shrink-0 rounded-full px-2.5 py-0.5 text-xs font-semibold ${badge.cls}`}>
              {badge.label}
            </span>
            {/* Kỳ invoice theo tháng: hiện luôn tháng đã chốt để không lẫn với kỳ đối soát giá vốn. */}
            {job.kind === "MONTHLY_INVOICE" && job.invoiceMonth ? (
              <span className="shrink-0 rounded-full border border-sky-200 bg-sky-50 px-2.5 py-0.5 text-xs font-semibold text-sky-800">
                Tháng {monthLabel(job.invoiceMonth)}
              </span>
            ) : null}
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
          <ReconCountChips counts={job.statusCounts} meta={RECON_COUNT_META} />
        </div>

        <ActionMenu items={menuItems} ariaLabel="Hành động khác cho lần đối soát này" />
      </div>

      <ConfirmDialog
        open={deleteOpen}
        title="Xoá lần đối soát"
        message={
          <>
            Xoá lần đối soát <span className="font-semibold">{job.sourceFile ?? "(không tên)"}</span>{" "}
            khỏi danh sách? Bản ghi vẫn được lưu ở hệ thống, chỉ ẩn khỏi danh sách và không thể hoàn
            tác trên giao diện.
          </>
        }
        confirmLabel="Xoá"
        danger
        loading={deleting}
        onConfirm={confirmDelete}
        onCancel={() => setDeleteOpen(false)}
      />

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
