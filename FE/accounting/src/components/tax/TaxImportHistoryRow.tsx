"use client";

import { type ReactNode, useMemo, useState } from "react";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { useLocations } from "@/features/location/hooks/use-locations";
import { useImportTaxJob, useRevokeImportTaxJob } from "@/features/tax/hooks/use-tax-rates";
import type {
  ImportTaxJob,
  ImportTaxJobDetail,
  ImportTaxJobStatus,
} from "@/features/tax/schemas/tax-schema";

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

/**
 * Format mốc cửa sổ (LocalDateTime "yyyy-MM-ddTHH:mm..." KHÔNG kèm timezone) theo đúng giờ đã nhập
 * (wall-clock) → "dd/MM/yyyy HH:mm", tránh lệch do quy đổi múi giờ.
 */
function formatWall(iso: string | null): string {
  if (!iso) {
    return "—";
  }
  const parts = iso.split("T");
  const [y, m, day] = (parts[0] ?? "").split("-");
  if (!y || !m || !day) {
    return "—";
  }
  return `${day}/${m}/${y} ${(parts[1] ?? "00:00").slice(0, 5)}`;
}

const STATUS_BADGE: Record<ImportTaxJobStatus, { label: string; cls: string }> = {
  SUCCEEDED: { label: "Thành công", cls: "bg-green-50 text-green-700" },
  FAILED: { label: "Thất bại", cls: "bg-red-50 text-red-700" },
  RUNNING: { label: "Đang chạy", cls: "bg-amber-50 text-amber-700" },
  PENDING: { label: "Chờ xử lý", cls: "bg-zinc-100 text-zinc-600" },
};

const CALC_LABEL: Record<string, string> = {
  quantity: "Quantity (US, WW)",
  package: "Package (EU, WW)",
};

/** 1 bản ghi import thuế: thanh tóm tắt (như log) + dropdown cảnh báo/dòng bỏ (lazy fetch). */
export function TaxImportHistoryRow({ job }: { job: ImportTaxJob }) {
  const [open, setOpen] = useState(false);
  // Lazy: chỉ fetch chi tiết khi mở dropdown.
  const detailQuery = useImportTaxJob(open ? job.jobId : null);
  const badge = STATUS_BADGE[job.status];

  // Thu hồi: chỉ job đã thành công và chưa thu hồi.
  const revoke = useRevokeImportTaxJob();
  const [confirmOpen, setConfirmOpen] = useState(false);
  const canRevoke = job.status === "SUCCEEDED" && !job.revokedAt;
  const doRevoke = () => {
    if (!job.jobId) {
      return;
    }
    revoke.mutate(job.jobId, { onSettled: () => setConfirmOpen(false) });
  };

  // Map location_id → tên xưởng (master data, cache 5p) để hiện tên thay vì id.
  const locations = useLocations();
  const locName = useMemo(() => {
    const byId = new Map((locations.data ?? []).map((l) => [l.id, l.name]));
    return (id: string | null | undefined): string => (id ? (byId.get(id) ?? id) : "—");
  }, [locations.data]);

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
              {job.calcType ? (
                <span className="shrink-0 rounded bg-brand/10 px-2 py-0.5 text-xs font-medium text-brand">
                  {CALC_LABEL[job.calcType] ?? job.calcType}
                </span>
              ) : null}
              {job.revokedAt ? (
                <span className="shrink-0 rounded bg-zinc-200 px-2 py-0.5 text-xs font-medium text-zinc-600">
                  Đã thu hồi
                </span>
              ) : null}
            </div>
            <p className="mt-0.5 text-xs text-zinc-500">
              {formatDate(job.createdAt)} ·{" "}
              <span className="text-zinc-600">
                {job.rowsTotal} dòng · {job.variantsPriced} variant cập nhật · {job.variantsCreated}{" "}
                variant tạo mới thuế · {job.productsNotFound} base chưa có DB · {job.rowsSkipped}{" "}
                dòng bỏ qua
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
            title="Xoá mềm toàn bộ thuế được import trong file này."
            className="shrink-0 rounded-md border border-red-300 px-3 py-1.5 text-sm font-medium text-red-700 hover:bg-red-50 disabled:opacity-40"
          >
            {revoke.isPending ? "Đang thu hồi..." : "Thu hồi"}
          </button>
        ) : null}
      </div>

      <ConfirmDialog
        open={confirmOpen}
        danger
        title="Thu hồi import thuế"
        message={
          <>
            Xoá toàn bộ thuế được import trong file <b>{job.sourceFile ?? "(không tên)"}</b>? Các
            cấu hình thuế của lần import này sẽ bị xoá mềm khỏi danh sách.
          </>
        }
        confirmLabel="Thu hồi"
        loading={revoke.isPending}
        onConfirm={doRevoke}
        onCancel={() => setConfirmOpen(false)}
      />

      {open ? (
        <div className="border-t border-zinc-100 px-4 py-3">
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
          ) : (
            <DetailGroups details={detailQuery.data?.details ?? []} job={job} locName={locName} />
          )}
        </div>
      ) : null}
    </div>
  );
}

function DetailGroups({
  details,
  job,
  locName,
}: {
  details: readonly ImportTaxJobDetail[];
  job: ImportTaxJob;
  locName: (id: string | null | undefined) => string;
}) {
  const notFound = details.filter((d) => d.type === "PRODUCT_NOT_FOUND");
  const skipped = details.filter((d) => d.type === "SKIPPED");

  if (job.status === "FAILED") {
    return <p className="text-sm text-red-700">Lỗi: {job.errorMessage ?? "Không rõ"}</p>;
  }
  if (notFound.length === 0 && skipped.length === 0) {
    return <p className="text-sm text-zinc-500">Không có cảnh báo — tất cả dòng đã áp thuế.</p>;
  }

  return (
    <div className="flex flex-col gap-3 text-sm">
      <Group
        title={`Base chưa có trên DB — cần tạo product/variant trước (${notFound.length})`}
        show={notFound.length > 0}
      >
        {notFound.map((d) => (
          <li key={`notfound-${d.shortcode}`} className="py-1 text-zinc-600">
            <code className="text-xs text-amber-700">{d.shortcode}</code> — {d.productName ?? ""}{" "}
            <span className="text-zinc-400">· tag: {d.locationId ?? "—"}</span>
          </li>
        ))}
      </Group>
      <Group title={`Dòng bỏ qua (${skipped.length})`} show={skipped.length > 0}>
        {skipped.map((d, i) => (
          <li key={`${d.shortcode}-${d.rowNumber}-${i}`} className="py-1 text-zinc-500">
            dòng {d.rowNumber ?? "?"} · {d.shortcode ?? ""} · {d.sizeName ?? ""} {d.colorName ?? ""}{" "}
            · {locName(d.locationId)} — {d.reason ?? ""}
          </li>
        ))}
      </Group>
    </div>
  );
}

function Group({ title, show, children }: { title: string; show: boolean; children: ReactNode }) {
  if (!show) {
    return null;
  }
  return (
    <div>
      <h4 className="mb-1 font-medium text-brand-navy">{title}</h4>
      <ul className="max-h-56 divide-y divide-zinc-100 overflow-y-auto rounded border border-zinc-100 px-3">
        {children}
      </ul>
    </div>
  );
}
