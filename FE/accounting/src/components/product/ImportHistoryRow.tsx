"use client";

import { type ReactNode, useMemo, useState } from "react";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { useLocations } from "@/features/location/hooks/use-locations";
import { usePriceImportJob, useRevokeImportJob } from "@/features/product/hooks/use-price-import";
import type {
  ImportJob,
  ImportJobDetail,
  ImportStatus,
} from "@/features/product/schemas/price-import-schema";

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
 * Format mốc window (LocalDateTime "yyyy-MM-ddTHH:mm..." KHÔNG kèm timezone) theo đúng giờ đã nhập
 * (wall-clock) → "dd/MM/yyyy HH:mm", tránh lệch do quy đổi múi giờ. null → null.
 */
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

const STATUS_BADGE: Record<ImportStatus, { label: string; cls: string }> = {
  SUCCEEDED: { label: "Thành công", cls: "bg-green-50 text-green-700" },
  FAILED: { label: "Thất bại", cls: "bg-red-50 text-red-700" },
  RUNNING: { label: "Đang chạy", cls: "bg-amber-50 text-amber-700" },
  PENDING: { label: "Chờ xử lý", cls: "bg-zinc-100 text-zinc-600" },
};

/** 1 bản ghi import: thanh tóm tắt (như log) + dropdown chi tiết "cần review" (lazy fetch). */
export function ImportHistoryRow({ job }: { job: ImportJob }) {
  const [open, setOpen] = useState(false);
  // Lazy: chỉ fetch chi tiết khi mở dropdown.
  const detailQuery = usePriceImportJob(open ? job.jobId : null);
  const badge = STATUS_BADGE[job.status];

  // Thu hồi: job giá XƯỞNG (fallback window khác) hoặc KM (khôi phục KM lần trước), đã thành công &
  // chưa thu hồi.
  const revoke = useRevokeImportJob();
  const [confirmOpen, setConfirmOpen] = useState(false);
  const isPromo = job.priceSource === "PROMOTION";
  const canRevoke =
    (job.priceSource === "FACTORY" || isPromo) && job.status === "SUCCEEDED" && !job.revokedAt;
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
              {job.revokedAt ? (
                <span className="shrink-0 rounded bg-zinc-200 px-2 py-0.5 text-xs font-medium text-zinc-600">
                  Đã thu hồi
                </span>
              ) : null}
            </div>
            <p className="mt-0.5 text-xs text-zinc-500">
              {formatDate(job.createdAt)} ·{" "}
              <span className="text-zinc-600">
                {job.rowsTotal} dòng · {job.variantsPriced} variant gán giá · {job.variantsCreated}{" "}
                variant + {job.productsCreated} product tạo mới · {job.rowsSkipped} dòng bỏ qua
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
            title={
              isPromo
                ? "Thu hồi lần import KM này; khôi phục bảng KM lần trước (nếu có)."
                : "Tắt (active=0) toàn bộ giá của lần import này; đối soát tự dùng window khác."
            }
            className="shrink-0 rounded-md border border-red-300 px-3 py-1.5 text-sm font-medium text-red-700 hover:bg-red-50 disabled:opacity-40"
          >
            {revoke.isPending ? "Đang thu hồi..." : "Thu hồi"}
          </button>
        ) : null}
      </div>

      <ConfirmDialog
        open={confirmOpen}
        danger
        title={isPromo ? "Thu hồi giá KM" : "Thu hồi giá xưởng"}
        message={
          isPromo ? (
            <>
              Thu hồi lần import KM <b>{job.sourceFile ?? "(không tên)"}</b>? Giá KM của lần này sẽ bị
              tắt và <b>khôi phục bảng KM lần trước</b> (nếu không có lần trước → về giá xưởng).
            </>
          ) : (
            <>
              Thu hồi giá của lần import <b>{job.sourceFile ?? "(không tên)"}</b>? Toàn bộ giá của lần
              này sẽ bị tắt; đối soát sẽ tự dùng window khác (hoặc giá nền 1/6).
            </>
          )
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
  details: readonly ImportJobDetail[];
  job: ImportJob;
  locName: (id: string | null | undefined) => string;
}) {
  const products = details.filter((d) => d.type === "CREATED_PRODUCT");
  const pending = details.filter((d) => d.type === "PRODUCT_NOT_CREATED");
  const variants = details.filter((d) => d.type === "CREATED_VARIANT");
  const skipped = details.filter((d) => d.type === "SKIPPED");

  if (job.status === "FAILED") {
    return <p className="text-sm text-red-700">Lỗi: {job.errorMessage ?? "Không rõ"}</p>;
  }
  if (
    products.length === 0 &&
    pending.length === 0 &&
    variants.length === 0 &&
    skipped.length === 0
  ) {
    return <p className="text-sm text-zinc-500">Không có mục cần review.</p>;
  }

  return (
    <div className="flex flex-col gap-3 text-sm">
      <Group
        title={`Product chưa tạo — cần thêm thủ công (${pending.length})`}
        show={pending.length > 0}
      >
        {pending.map((d) => (
          <li key={`pending-${d.shortcode}`} className="py-1 text-zinc-600">
            <code className="text-xs text-amber-700">{d.shortcode}</code> — {d.productName ?? ""}{" "}
            <span className="text-zinc-400">· xưởng: {locName(d.locationId)}</span>
          </li>
        ))}
      </Group>
      <Group title={`Product tạo mới (${products.length})`} show={products.length > 0}>
        {products.map((d) => (
          <li key={d.shortcode} className="py-1 text-zinc-600">
            <code className="text-xs text-brand">{d.shortcode}</code> — {d.productName ?? ""}{" "}
            <span className="text-zinc-400">· xưởng: {locName(job.locationId)}</span>
          </li>
        ))}
      </Group>
      <Group title={`Variant tạo mới (${variants.length})`} show={variants.length > 0}>
        {variants.map((d) => (
          <li key={d.variantId ?? d.sku} className="py-1 text-zinc-600">
            <code className="text-xs text-brand">{d.shortcode}</code> · {d.sizeName ?? "?"} ·{" "}
            {d.colorName ?? "All color"} ·{" "}
            <span className="text-zinc-500">{locName(d.locationId)}</span> ·{" "}
            <span className="font-mono text-xs">{d.sku ?? ""}</span>
          </li>
        ))}
      </Group>
      <Group title={`Dòng bỏ qua (${skipped.length})`} show={skipped.length > 0}>
        {skipped.map((d, i) => (
          <li key={`${d.shortcode}-${d.rowNumber}-${i}`} className="py-1 text-zinc-500">
            dòng {d.rowNumber ?? "?"} · {d.shortcode ?? d.sku ?? ""} · {d.sizeName ?? ""}{" "}
            {d.colorName ?? ""} — {d.reason ?? ""}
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
