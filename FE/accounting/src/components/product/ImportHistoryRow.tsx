"use client";

import { type ReactNode, useState } from "react";
import { usePriceImportJob } from "@/features/product/hooks/use-price-import";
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

  return (
    <div className="rounded-md border border-zinc-200 bg-white">
      <button
        type="button"
        onClick={() => setOpen((v) => !v)}
        aria-expanded={open}
        className="flex w-full items-center gap-3 px-4 py-3 text-left hover:bg-zinc-50"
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
          </div>
          <p className="mt-0.5 text-xs text-zinc-500">
            {formatDate(job.createdAt)} ·{" "}
            <span className="text-zinc-600">
              {job.rowsTotal} dòng · {job.variantsPriced} variant gán giá ·{" "}
              {job.variantsCreated} variant + {job.productsCreated} product tạo mới ·{" "}
              {job.rowsSkipped} dòng bỏ qua
            </span>
          </p>
        </div>
      </button>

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
            <DetailGroups details={detailQuery.data?.details ?? []} job={job} />
          )}
        </div>
      ) : null}
    </div>
  );
}

function DetailGroups({ details, job }: { details: readonly ImportJobDetail[]; job: ImportJob }) {
  const products = details.filter((d) => d.type === "CREATED_PRODUCT");
  const variants = details.filter((d) => d.type === "CREATED_VARIANT");
  const skipped = details.filter((d) => d.type === "SKIPPED");

  if (job.status === "FAILED") {
    return (
      <p className="text-sm text-red-700">Lỗi: {job.errorMessage ?? "Không rõ"}</p>
    );
  }
  if (products.length === 0 && variants.length === 0 && skipped.length === 0) {
    return <p className="text-sm text-zinc-500">Không có mục cần review.</p>;
  }

  return (
    <div className="flex flex-col gap-3 text-sm">
      <Group title={`Product tạo mới (${products.length})`} show={products.length > 0}>
        {products.map((d) => (
          <li key={d.shortcode} className="py-1 text-zinc-600">
            <code className="text-xs text-brand">{d.shortcode}</code> — {d.productName ?? ""}
          </li>
        ))}
      </Group>
      <Group title={`Variant tạo mới (${variants.length})`} show={variants.length > 0}>
        {variants.map((d) => (
          <li key={d.variantId ?? d.sku} className="py-1 text-zinc-600">
            <code className="text-xs text-brand">{d.shortcode}</code> · {d.sizeName ?? "?"} ·{" "}
            {d.colorName ?? "All color"} · {d.locationId ?? "?"} ·{" "}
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

function Group({
  title,
  show,
  children,
}: {
  title: string;
  show: boolean;
  children: ReactNode;
}) {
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
