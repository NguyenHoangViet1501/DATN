"use client";

import { useMemo, useState } from "react";
import {
  AlertCircle,
  Building2,
  Calendar,
  ChevronRight,
  Clock,
  FileSpreadsheet,
  RotateCcw,
} from "lucide-react";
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
  const ymd = datePart.split("-");
  const [y, m, day] = ymd;
  if (!y || !m || !day) {
    return null;
  }
  return `${day}/${m}/${y} ${(parts[1] ?? "00:00").slice(0, 5)}`;
}

const STATUS_BADGE: Record<SupplierImportStatus, { label: string; dot: string; cls: string }> = {
  SUCCEEDED: {
    label: "Thành công",
    dot: "bg-emerald-500",
    cls: "bg-emerald-50 text-emerald-700 border-emerald-200/70",
  },
  FAILED: {
    label: "Thất bại",
    dot: "bg-red-500",
    cls: "bg-red-50 text-red-700 border-red-200/70",
  },
  RUNNING: {
    label: "Đang chạy",
    dot: "bg-amber-500 animate-pulse",
    cls: "bg-amber-50 text-amber-700 border-amber-200/70",
  },
  PENDING: {
    label: "Chờ xử lý",
    dot: "bg-zinc-400",
    cls: "bg-zinc-100 text-zinc-600 border-zinc-200",
  },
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
    <div className="group rounded-xl border border-zinc-200/80 bg-white shadow-2xs hover:border-zinc-300 hover:shadow-xs transition-all duration-150">
      <div className="flex w-full items-start sm:items-center gap-3.5 p-3.5 sm:p-4">
        {/* Nút bấm mở rộng (toàn bộ khu vực nội dung) */}
        <button
          type="button"
          onClick={() => setOpen((v) => !v)}
          aria-expanded={open}
          className="flex min-w-0 flex-1 items-start gap-3 text-left focus:outline-none cursor-pointer"
        >
          {/* Icon file bảng tính kèm mũi tên xoay */}
          <div className="relative mt-0.5 flex h-9 w-9 shrink-0 items-center justify-center rounded-lg border border-emerald-200/60 bg-emerald-50/70 text-emerald-600 group-hover:border-brand/40 group-hover:bg-brand/5 group-hover:text-brand transition-colors">
            <FileSpreadsheet className="h-4 w-4" />
            <span className="absolute -bottom-1 -right-1 flex h-4 w-4 items-center justify-center rounded-full border border-zinc-200 bg-white shadow-2xs">
              <ChevronRight
                className={`h-2.5 w-2.5 text-zinc-400 transition-transform duration-200 ${
                  open ? "rotate-90 text-brand" : ""
                }`}
              />
            </span>
          </div>

          <div className="min-w-0 flex-1">
            {/* Dòng 1: Tên file & Các huy hiệu trạng thái */}
            <div className="flex flex-wrap items-center gap-2">
              <span className="truncate text-sm font-semibold text-brand-navy group-hover:text-brand transition-colors">
                {job.sourceFile ?? "(không tên)"}
              </span>

              {/* Huy hiệu trạng thái */}
              <span
                className={`inline-flex items-center gap-1.5 rounded-md border px-2 py-0.5 text-[11px] font-semibold ${badge.cls}`}
              >
                <span className={`h-1.5 w-1.5 rounded-full ${badge.dot}`} />
                {badge.label}
              </span>

              {/* Huy hiệu đã thu hồi */}
              {job.revokedAt ? (
                <span className="inline-flex items-center gap-1 rounded-md border border-zinc-200 bg-zinc-100 px-2 py-0.5 text-[11px] font-medium text-zinc-600">
                  <RotateCcw className="h-3 w-3 text-zinc-400" />
                  Đã thu hồi
                </span>
              ) : null}

              {/* Huy hiệu xưởng */}
              {locationName && locationName !== "—" ? (
                <span className="inline-flex items-center gap-1 rounded-md border border-slate-200 bg-slate-100/80 px-2 py-0.5 text-[11px] font-medium text-slate-700">
                  <Building2 className="h-3 w-3 text-slate-400" />
                  Xưởng: {locationName}
                </span>
              ) : null}
            </div>

            {/* Dòng 2: Thời gian & Chỉ số dòng dữ liệu */}
            <div className="mt-1 flex flex-wrap items-center gap-x-2 gap-y-1 text-xs text-zinc-500">
              <span className="inline-flex items-center gap-1 font-medium text-zinc-600">
                <Clock className="h-3.5 w-3.5 text-zinc-400 shrink-0" />
                {formatDate(job.createdAt)}
              </span>
              <span className="text-zinc-300">·</span>
              <span>
                <strong className="font-semibold text-zinc-800">
                  {job.rowsTotal.toLocaleString()}
                </strong>{" "}
                dòng
              </span>
              <span className="text-zinc-300">·</span>
              <span>
                <strong className="font-semibold text-zinc-800">
                  {job.variantsPriced.toLocaleString()}
                </strong>{" "}
                variant gán giá
              </span>
              <span className="text-zinc-300">·</span>
              <span>
                <strong className="font-semibold text-zinc-800">{job.variantsCreated}</strong>{" "}
                variant tạo mới
              </span>
              <span className="text-zinc-300">·</span>
              <span>
                {job.rowsSkipped > 0 ? (
                  <span className="font-semibold text-amber-600">
                    {job.rowsSkipped} dòng bỏ qua
                  </span>
                ) : (
                  <span>0 dòng bỏ qua</span>
                )}
              </span>
            </div>

            {/* Dòng 3: Khoảng thời gian áp dụng */}
            {job.applyFrom ? (
              <div className="mt-1 flex items-center gap-1.5 text-xs text-zinc-500">
                <Calendar className="h-3.5 w-3.5 text-zinc-400 shrink-0" />
                <span>Áp dụng:</span>
                <span className="font-semibold text-brand-navy">{formatWall(job.applyFrom)}</span>
                <span className="text-zinc-400">→</span>
                {job.applyTo ? (
                  <span className="font-semibold text-brand-navy">{formatWall(job.applyTo)}</span>
                ) : (
                  <span className="font-semibold text-emerald-700">vô thời hạn</span>
                )}
              </div>
            ) : null}
          </div>
        </button>

        {/* Nút thu hồi */}
        {canRevoke ? (
          <button
            type="button"
            onClick={() => setConfirmOpen(true)}
            disabled={revoke.isPending}
            title="Tắt (active=0) toàn bộ giá trả sup của lần nhập này; giữ lịch sử."
            className="shrink-0 inline-flex items-center gap-1.5 rounded-lg border border-red-200 bg-white px-3 py-1.5 text-xs font-semibold text-red-600 shadow-2xs hover:bg-red-50 hover:border-red-300 hover:text-red-700 transition-all cursor-pointer disabled:opacity-40"
          >
            <RotateCcw className="h-3.5 w-3.5 shrink-0" />
            <span>{revoke.isPending ? "Đang thu hồi..." : "Thu hồi"}</span>
          </button>
        ) : null}
      </div>

      <ConfirmDialog
        open={confirmOpen}
        danger
        title="Thu hồi giá trả sup"
        message={
          <>
            Thu hồi lần nhập <b>{job.sourceFile ?? "(không tên)"}</b>? Toàn bộ giá trả sup của lần
            này sẽ bị tắt (giữ lịch sử); các đợt giá khác không bị ảnh hưởng.
          </>
        }
        confirmLabel="Thu hồi"
        loading={revoke.isPending}
        onConfirm={doRevoke}
        onCancel={() => setConfirmOpen(false)}
      />

      {/* Khu vực chi tiết mở rộng */}
      {open ? (
        <div className="border-t border-zinc-100 bg-slate-50/50 p-4 rounded-b-xl text-xs">
          {detailQuery.isLoading ? (
            <div className="flex items-center gap-2 py-2 text-xs text-zinc-500">
              <div className="h-3.5 w-3.5 animate-spin rounded-full border-2 border-brand border-t-transparent" />
              <span>Đang tải chi tiết bảng giá trả sup...</span>
            </div>
          ) : detailQuery.isError ? (
            <div className="flex items-center justify-between rounded-lg border border-red-200 bg-red-50/70 p-2.5 text-xs text-red-700">
              <div className="flex items-center gap-2">
                <AlertCircle className="h-4 w-4 shrink-0" />
                <span>Không tải được chi tiết.</span>
              </div>
              <button
                type="button"
                onClick={() => void detailQuery.refetch()}
                className="rounded-md border border-red-300 bg-white px-2.5 py-1 text-xs font-medium text-red-700 hover:bg-red-50 transition-colors"
              >
                Thử lại
              </button>
            </div>
          ) : skipped.length === 0 ? (
            <p className="py-1 text-xs text-zinc-500">
              Không có dòng nào bị bỏ qua. Toàn bộ dữ liệu hợp lệ.
            </p>
          ) : (
            <div>
              <h4 className="mb-1.5 text-xs font-bold uppercase tracking-wider text-zinc-700">
                Dòng bỏ qua ({skipped.length})
              </h4>
              <ul className="max-h-56 divide-y divide-zinc-100 overflow-y-auto rounded-lg border border-zinc-200/80 bg-white px-3 shadow-2xs">
                {skipped.map((d, i) => (
                  <li key={i} className="py-1.5 text-zinc-600">
                    dòng {d.rowNumber ?? "?"} ·{" "}
                    <code className="rounded bg-zinc-100 px-1 py-0.5 font-mono text-[11px] text-zinc-800">
                      {d.shortcode ?? ""}
                    </code>{" "}
                    {d.sizeName ?? ""} {d.colorName ?? ""} —{" "}
                    <span className="text-amber-700">{d.reason ?? ""}</span>
                  </li>
                ))}
              </ul>
            </div>
          )}
        </div>
      ) : null}
    </div>
  );
}
