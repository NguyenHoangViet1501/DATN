"use client";

import { type ReactNode, useState } from "react";
import { ChevronRight, FilePen, PackageX, RefreshCw, Undo2, Wallet } from "lucide-react";
import { Button } from "@/components/ui/Button";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import { useRevokeRevenueHistory } from "@/features/revenue/hooks/use-revenue-history";
import type {
  RevenueHistoryBatch,
  RevenueHistoryKind,
} from "@/features/revenue/schemas/revenue-history-schema";
import { RevenueHistoryChangesTable } from "./RevenueHistoryChangesTable";

const DATE_FMT = new Intl.DateTimeFormat("vi-VN", {
  dateStyle: "short",
  timeStyle: "short",
  timeZone: "Asia/Ho_Chi_Minh",
});

function formatDateTime(iso: string | null): string {
  if (!iso) {
    return "—";
  }
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? "—" : DATE_FMT.format(d);
}

const KIND_META: Record<RevenueHistoryKind, { label: string; cls: string; icon: ReactNode }> = {
  PAYMENT_HISTORY: {
    label: "Bổ sung payment_history",
    cls: "border-sky-200/70 bg-sky-50 text-sky-700",
    icon: <Wallet className="h-4 w-4" />,
  },
  LINE_CORRECTION: {
    label: "Nhập file sửa đối soát",
    cls: "border-amber-200/70 bg-amber-50 text-amber-700",
    icon: <FilePen className="h-4 w-4" />,
  },
  REMAKE: {
    label: "Nhập file remake",
    cls: "border-rose-200/70 bg-rose-50 text-rose-700",
    icon: <PackageX className="h-4 w-4" />,
  },
  REPRICE: {
    label: "Đối soát lại theo bảng giá",
    cls: "border-violet-200/70 bg-violet-50 text-violet-700",
    icon: <RefreshCw className="h-4 w-4" />,
  },
};

/** 1 đợt thay đổi: thẻ tóm tắt + bảng trước → sau (mở ra mới tải) + nút thu hồi. */
export function RevenueHistoryBatchCard({
  jobId,
  batch,
}: {
  jobId: string;
  batch: RevenueHistoryBatch;
}) {
  const [open, setOpen] = useState(false);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const revoke = useRevokeRevenueHistory(jobId);
  const meta = KIND_META[batch.kind];
  const revoked = batch.revokedAt !== null;

  const confirmRevoke = () => {
    revoke.mutate(batch.batchId, { onSuccess: () => setConfirmOpen(false) });
  };

  return (
    <div
      className={`rounded-xl border border-zinc-200/80 bg-white shadow-2xs ${revoked ? "opacity-75" : ""}`}
    >
      <div className="flex flex-col gap-3 p-4 sm:flex-row sm:items-center">
        <button
          type="button"
          onClick={() => setOpen((v) => !v)}
          aria-expanded={open}
          className="flex min-w-0 flex-1 items-start gap-3 text-left"
        >
          <span
            className={`relative mt-0.5 flex h-9 w-9 shrink-0 items-center justify-center rounded-lg border ${meta.cls}`}
          >
            {meta.icon}
            <ChevronRight
              className={`absolute -bottom-1 -right-1 h-4 w-4 rounded-full border border-zinc-200 bg-white p-0.5 text-zinc-400 transition-transform ${open ? "rotate-90 text-brand" : ""}`}
            />
          </span>
          <span className="min-w-0 flex-1">
            <span className="flex flex-wrap items-center gap-2">
              <span className={`rounded-full border px-2 py-0.5 text-xs font-semibold ${meta.cls}`}>
                {meta.label}
              </span>
              {batch.sourceFile ? (
                <span className="truncate text-sm font-semibold text-brand-navy">
                  {batch.sourceFile}
                </span>
              ) : null}
              {revoked ? (
                <span className="rounded-full border border-zinc-300 bg-zinc-100 px-2 py-0.5 text-xs text-zinc-600">
                  Đã thu hồi
                </span>
              ) : null}
            </span>
            <span className="mt-1 block text-xs text-zinc-500">
              {formatDateTime(batch.createdAt)}
              {batch.createdBy ? ` · ${batch.createdBy}` : ""} · {batch.ordersChanged} đơn thay đổi
              · {batch.ordersMatchedAfter} đơn khớp sau đợt
              {batch.remakesAdded > 0 ? ` · ${batch.remakesAdded} package remake` : ""}
            </span>
            {revoked ? (
              <span className="mt-0.5 block text-xs text-zinc-500">
                Thu hồi lúc {formatDateTime(batch.revokedAt)}
                {batch.revokedBy ? ` · ${batch.revokedBy}` : ""}
              </span>
            ) : null}
          </span>
        </button>
        {batch.canRevoke ? (
          <Button
            variant="outline"
            size="sm"
            className="border-red-200 text-red-600 hover:bg-red-50"
            leftIcon={<Undo2 className="h-3.5 w-3.5" />}
            onClick={() => setConfirmOpen(true)}
          >
            Thu hồi
          </Button>
        ) : null}
      </div>
      {open ? <RevenueHistoryChangesTable jobId={jobId} batchId={batch.batchId} /> : null}
      <ConfirmDialog
        open={confirmOpen}
        danger
        title="Thu hồi đợt thay đổi"
        message={
          <>
            Trả <strong>{batch.ordersChanged} đơn</strong> về đúng trạng thái trước đợt “
            {meta.label}”
            {batch.remakesAdded > 0 ? ` và gỡ ${batch.remakesAdded} package remake đã thêm` : ""}?
            {revoke.isError ? (
              <span className="mt-2 block text-red-600">{authErrorMessage(revoke.error)}</span>
            ) : null}
          </>
        }
        confirmLabel="Thu hồi"
        loading={revoke.isPending}
        onConfirm={confirmRevoke}
        onCancel={() => {
          setConfirmOpen(false);
          revoke.reset();
        }}
      />
    </div>
  );
}
