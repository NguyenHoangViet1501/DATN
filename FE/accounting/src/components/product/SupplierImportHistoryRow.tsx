"use client";

import { useMemo, useState } from "react";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { useLocations } from "@/features/location/hooks/use-locations";
import {
  useRevokeSupplierImportJob,
  useSupplierImportJob,
} from "@/features/supplier-price/hooks/use-supplier-price-import";
import type {
  SupplierImportJob,
  SupplierImportStatus,
} from "@/features/supplier-price/schemas/supplier-import-schema";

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

/** Mốc window là LocalDateTime (không timezone) → hiển thị đúng giờ đã nhập, không quy đổi. */
function formatWall(iso: string | null): string | null {
  if (!iso) {
    return null;
  }
  const parts = iso.split("T");
  const datePart = parts[0];
  if (!datePart) {
    return null;
  }
  const [y, m, day] = datePart.split("-");
  if (!y || !m || !day) {
    return null;
  }
  return `${day}/${m}/${y} ${(parts[1] ?? "00:00").slice(0, 5)}`;
}

const STATUS_BADGE: Record<SupplierImportStatus, { label: string; cls: string }> = {
  SUCCEEDED: { label: "Thành công", cls: "bg-green-50 text-green-700" },
  FAILED: { label: "Thất bại", cls: "bg-red-50 text-red-700" },
  RUNNING: { label: "Đang chạy", cls: "bg-amber-50 text-amber-700" },
  PENDING: { label: "Chờ xử lý", cls: "bg-zinc-100 text-zinc-600" },
};

/** 1 lượt import giá trả sup: tóm tắt + dropdown chi tiết (lazy) + nút thu hồi. */
export function SupplierImportHistoryRow({ job }: { job: SupplierImportJob }) {
  const [open, setOpen] = useState(false);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const detailQuery = useSupplierImportJob(open ? job.jobId : null);
  const revoke = useRevokeSupplierImportJob();
  const badge = STATUS_BADGE[job.status];
  const canRevoke = job.status === "SUCCEEDED" && !job.revokedAt;

  const locations = useLocations();
  const locationName = useMemo(() => {
    const byId = new Map((locations.data ?? []).map((l) => [l.id, l.name]));
    return job.locationId ? (byId.get(job.locationId) ?? job.locationId) : "—";
  }, [locations.data, job.locationId]);

  const doRevoke = () => {
    if (!job.jobId) {
      return;
    }
    revoke.mutate(job.jobId, { onSettled: () => setConfirmOpen(false) });
  };

  const skipped = (detailQuery.data?.details ?? []).filter((d) => d.type === "SKIPPED");

  return (
    <div className="rounded-md border border-zinc-200 bg-white">
      <div className="flex w-full items-center gap-2 pr-3 hover:bg-zinc-50">
        <button
          type="button"
          onClick={() => setOpen((v) => !v)}
          aria-expanded={open}
          className="flex min-w-0 flex-1 items-center gap-3 px-4 py-3 text-left"
        >
          <span className="text-zinc-400">{open ? "▾" : "▸"}</span>
          <div className="min-w-0 flex-1">
            <div className="flex items-center gap-2">
              <span className="truncate font-medium text-brand-navy">
                {job.sourceFile ?? "(không tên)"}
              </span>
              <span className={`shrink-0 rounded px-2 py-0.5 text-xs font-medium ${badge.cls}`}>
                {badge.label}
              </span>
              {job.revokedAt ? (
                <span className="shrink-0 rounded bg-zinc-200 px-2 py-0.5 text-xs font-medium text-zinc-600">
                  Đã thu hồi
                </span>
              ) : null}
            </div>
            <p className="mt-0.5 text-xs text-zinc-500">
              {formatDate(job.createdAt)} · xưởng {locationName} ·{" "}
              <span className="text-zinc-600">
                {job.rowsTotal} dòng · {job.variantsPriced} variant gán giá · {job.variantsCreated}{" "}
                variant tạo mới · {job.rowsSkipped} dòng bỏ qua
              </span>
            </p>
            {job.applyFrom ? (
              <p className="mt-0.5 text-xs">
                <span className="text-zinc-500">Áp dụng: </span>
                <span className="font-medium text-brand-navy">{formatWall(job.applyFrom)}</span>
                <span className="text-zinc-500"> → </span>
                {job.applyTo ? (
                  <span className="font-medium text-brand-navy">{formatWall(job.applyTo)}</span>
                ) : (
                  <span className="font-medium text-emerald-700">vô thời hạn</span>
                )}
              </p>
            ) : null}
          </div>
        </button>
        {canRevoke ? (
          <button
            type="button"
            onClick={() => setConfirmOpen(true)}
            disabled={revoke.isPending}
            title="Tắt (active=0) toàn bộ giá trả sup của lần import này; giữ lịch sử."
            className="shrink-0 rounded-md border border-red-300 px-3 py-1.5 text-sm font-medium text-red-700 hover:bg-red-50 disabled:opacity-40"
          >
            {revoke.isPending ? "Đang thu hồi..." : "Thu hồi"}
          </button>
        ) : null}
      </div>

      <ConfirmDialog
        open={confirmOpen}
        danger
        title="Thu hồi giá trả sup"
        message={
          <>
            Thu hồi lần import <b>{job.sourceFile ?? "(không tên)"}</b>? Toàn bộ giá trả sup của lần
            này sẽ bị tắt (giữ lịch sử); các đợt giá khác không bị ảnh hưởng.
          </>
        }
        confirmLabel="Thu hồi"
        loading={revoke.isPending}
        onConfirm={doRevoke}
        onCancel={() => setConfirmOpen(false)}
      />

      {open ? (
        <div className="border-t border-zinc-100 px-4 py-3 text-xs">
          {detailQuery.isLoading ? (
            <p className="text-sm text-zinc-500">Đang tải chi tiết...</p>
          ) : detailQuery.isError ? (
            <div className="flex items-center gap-2 text-sm text-red-700">
              <span>Không tải được chi tiết.</span>
              <button
                type="button"
                onClick={() => void detailQuery.refetch()}
                className="rounded border border-zinc-300 px-2 py-0.5 text-xs font-medium text-zinc-700 hover:bg-zinc-100"
              >
                Thử lại
              </button>
            </div>
          ) : skipped.length === 0 ? (
            <p className="text-sm text-zinc-500">Không có dòng nào bị bỏ qua.</p>
          ) : (
            <ul className="max-h-56 overflow-y-auto">
              {skipped.map((d, i) => (
                <li key={i} className="border-t border-zinc-100 py-1 text-zinc-600 first:border-0">
                  dòng {d.rowNumber ?? "?"} · {d.shortcode ?? ""} {d.sizeName ?? ""}{" "}
                  {d.colorName ?? ""} — {d.reason ?? ""}
                </li>
              ))}
            </ul>
          )}
        </div>
      ) : null}
    </div>
  );
}
