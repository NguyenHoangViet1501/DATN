"use client";

import { type ReactNode, useState } from "react";
import {
  AlertCircle,
  ChevronRight,
  Clock,
  FileSpreadsheet,
  Layers,
  MapPin,
  PlusCircle,
  RefreshCw,
  Trash2,
} from "lucide-react";
import { useProductUpdateJobDetail } from "@/features/product/hooks/use-product-update";
import type {
  ProductUpdateDetail,
  ProductUpdateJob,
  ProductUpdateStatus,
} from "@/features/product/schemas/product-update-schema";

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

const STATUS_BADGE: Record<ProductUpdateStatus, { label: string; dot: string; cls: string }> = {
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

/** 1 bản ghi update sản phẩm: thẻ hiện đại đồng bộ + dropdown chi tiết từng thay đổi (lazy fetch). */
export function ProductUpdateHistoryRow({ job }: { job: ProductUpdateJob }) {
  const [open, setOpen] = useState(false);
  // Lazy: chỉ fetch chi tiết khi mở dropdown.
  const detailQuery = useProductUpdateJobDetail(open ? job.jobId : null);
  const badge = STATUS_BADGE[job.status];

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
          <div className="relative mt-0.5 flex h-9 w-9 shrink-0 items-center justify-center rounded-lg border border-blue-200/60 bg-blue-50/70 text-blue-600 group-hover:border-brand/40 group-hover:bg-brand/5 group-hover:text-brand transition-colors">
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

              {/* Huy hiệu tổng số dòng */}
              <span className="inline-flex items-center gap-1 rounded-md border border-slate-200 bg-slate-100/80 px-2 py-0.5 text-[11px] font-medium text-slate-700">
                <Layers className="h-3 w-3 text-slate-400" />
                {job.rowsTotal.toLocaleString()} dòng file
              </span>
            </div>

            {/* Dòng 2: Thời gian & Chỉ số chi tiết */}
            <div className="mt-1 flex flex-wrap items-center gap-x-2 gap-y-1 text-xs text-zinc-500">
              <span className="inline-flex items-center gap-1 font-medium text-zinc-600">
                <Clock className="h-3.5 w-3.5 text-zinc-400 shrink-0" />
                {formatDate(job.createdAt)}
              </span>
              <span className="text-zinc-300">·</span>
              <span>
                <strong className="font-semibold text-emerald-700">+{job.variantsCreated}</strong> variant tạo mới
              </span>
              <span className="text-zinc-300">·</span>
              <span>
                <strong className="font-semibold text-blue-700">{job.variantsUpdated}</strong> sửa SKU
              </span>
              <span className="text-zinc-300">·</span>
              <span>
                <strong className="font-semibold text-purple-700">{job.locationsUpdated}</strong> đổi location
              </span>
              <span className="text-zinc-300">·</span>
              <span>
                <strong className="font-semibold text-zinc-700">{job.variantsUnchanged.toLocaleString()}</strong> giữ nguyên
              </span>
              <span className="text-zinc-300">·</span>
              <span>
                {job.rowsSkipped > 0 ? (
                  <span className="font-semibold text-amber-600">{job.rowsSkipped} bỏ qua</span>
                ) : (
                  <span>0 bỏ qua</span>
                )}
              </span>
            </div>
          </div>
        </button>
      </div>

      {/* Khu vực chi tiết mở rộng */}
      {open ? (
        <div className="border-t border-zinc-100 bg-slate-50/50 p-4 rounded-b-xl text-xs">
          {detailQuery.isLoading ? (
            <div className="flex items-center gap-2 py-2 text-xs text-zinc-500">
              <div className="h-3.5 w-3.5 animate-spin rounded-full border-2 border-brand border-t-transparent" />
              <span>Đang tải chi tiết các thay đổi...</span>
            </div>
          ) : detailQuery.isError ? (
            <div className="flex items-center justify-between rounded-lg border border-red-200 bg-red-50/70 p-2.5 text-xs text-red-700">
              <div className="flex items-center gap-2">
                <AlertCircle className="h-4 w-4 shrink-0" />
                <span>Không tải được chi tiết thay đổi.</span>
              </div>
              <button
                type="button"
                onClick={() => void detailQuery.refetch()}
                className="rounded-md border border-red-300 bg-white px-2.5 py-1 text-xs font-medium text-red-700 hover:bg-red-50 transition-colors"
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

function DetailGroups({
  details,
  job,
}: {
  details: readonly ProductUpdateDetail[];
  job: ProductUpdateJob;
}) {
  if (job.status === "FAILED") {
    return <p className="text-sm font-medium text-red-700">Lỗi: {job.errorMessage ?? "Không rõ"}</p>;
  }

  const skuUpdated = details.filter((d) => d.action === "SKU_UPDATED");
  const created = details.filter((d) => d.action === "VARIANT_CREATED");
  const deleted = details.filter((d) => d.action === "VARIANT_DELETED");
  const locUpdated = details.filter((d) => d.action === "LOCATION_UPDATED");
  const locCreated = details.filter((d) => d.action === "LOCATION_CREATED");
  const productCreated = details.filter((d) => d.action === "PRODUCT_CREATED");
  const categoryCreated = details.filter((d) => d.action === "CATEGORY_CREATED");
  const skipped = details.filter((d) => d.action === "SKIPPED");

  if (details.length === 0) {
    return <p className="py-1 text-xs text-zinc-500">Không có thay đổi nào được ghi lại.</p>;
  }

  return (
    <div className="flex flex-col gap-3.5">
      <Group
        title={`Đổi SKU (${skuUpdated.length})`}
        icon={<RefreshCw className="h-3.5 w-3.5 text-blue-600" />}
        show={skuUpdated.length > 0}
      >
        {skuUpdated.map((d, i) => (
          <li key={`sku-${d.variantId}-${i}`} className="py-1.5 text-zinc-600">
            <code className="rounded bg-blue-50 px-1.5 py-0.5 font-mono text-[11px] font-semibold text-blue-800 border border-blue-200/60">
              {d.shortcode ?? ""}
            </code>{" "}
            <span className="text-zinc-400">(dòng {d.rowNumber ?? "?"})</span> ·{" "}
            <span className="font-mono text-zinc-400 line-through">{d.oldValue ?? ""}</span>{" "}
            → <span className="font-mono font-semibold text-brand-navy">{d.newValue ?? ""}</span>
          </li>
        ))}
      </Group>

      <Group
        title={`Variant tạo mới (${created.length})`}
        icon={<PlusCircle className="h-3.5 w-3.5 text-emerald-600" />}
        show={created.length > 0}
      >
        {created.map((d, i) => (
          <li key={`new-${d.variantId}-${i}`} className="py-1.5 text-zinc-600">
            <code className="rounded bg-emerald-50 px-1.5 py-0.5 font-mono text-[11px] font-semibold text-emerald-800 border border-emerald-200/60">
              {d.shortcode ?? ""}
            </code>{" "}
            · <span className="font-mono text-zinc-700">{d.sku ?? ""}</span>{" "}
            <span className="text-zinc-400">· {d.locationId ?? ""}</span>
          </li>
        ))}
      </Group>

      <Group
        title={`Variant xoá (${deleted.length})`}
        icon={<Trash2 className="h-3.5 w-3.5 text-rose-600" />}
        show={deleted.length > 0}
      >
        {deleted.map((d, i) => (
          <li key={`del-${d.variantId}-${i}`} className="py-1.5 text-zinc-600">
            <code className="rounded bg-rose-50 px-1.5 py-0.5 font-mono text-[11px] font-semibold text-rose-700 border border-rose-200/60">
              {d.shortcode ?? ""}
            </code>{" "}
            · <span className="font-mono text-zinc-700">{d.sku ?? ""}</span>{" "}
            <span className="text-zinc-400">· {d.note ?? ""}</span>
          </li>
        ))}
      </Group>

      <Group
        title={`Location thay đổi (${locUpdated.length})`}
        icon={<MapPin className="h-3.5 w-3.5 text-purple-600" />}
        show={locUpdated.length > 0}
      >
        {locUpdated.map((d, i) => (
          <li key={`loc-${d.locationId}-${d.field}-${i}`} className="py-1.5 text-zinc-600">
            <span className="font-semibold text-zinc-700">{d.locationId ?? ""}</span> · {d.field ?? ""}:{" "}
            <span className="text-zinc-400 line-through">{d.oldValue ?? "(trống)"}</span> →{" "}
            <span className="font-semibold text-brand-navy">{d.newValue ?? ""}</span>
          </li>
        ))}
      </Group>

      <Group
        title={`Location tạo mới (${locCreated.length})`}
        icon={<PlusCircle className="h-3.5 w-3.5 text-purple-600" />}
        show={locCreated.length > 0}
      >
        {locCreated.map((d, i) => (
          <li key={`loccr-${d.locationId}-${i}`} className="py-1.5 text-zinc-600">
            <span className="font-semibold text-zinc-800">{d.locationId ?? ""}</span> — {d.newValue ?? ""}
          </li>
        ))}
      </Group>

      <Group
        title={`Product tạo mới (${productCreated.length})`}
        icon={<PlusCircle className="h-3.5 w-3.5 text-brand" />}
        show={productCreated.length > 0}
      >
        {productCreated.map((d, i) => (
          <li key={`prod-${d.shortcode}-${i}`} className="py-1.5 text-zinc-600">
            <code className="rounded bg-brand/10 px-1.5 py-0.5 font-mono text-[11px] font-semibold text-brand">
              {d.shortcode ?? ""}
            </code>{" "}
            — {d.newValue ?? ""}
          </li>
        ))}
      </Group>

      <Group
        title={`Category tạo mới (${categoryCreated.length})`}
        icon={<PlusCircle className="h-3.5 w-3.5 text-indigo-600" />}
        show={categoryCreated.length > 0}
      >
        {categoryCreated.map((d, i) => (
          <li key={`cat-${i}`} className="py-1.5 text-zinc-600">
            {d.newValue ?? ""}
          </li>
        ))}
      </Group>

      <Group
        title={`Dòng bỏ qua (${skipped.length})`}
        icon={<AlertCircle className="h-3.5 w-3.5 text-amber-600" />}
        show={skipped.length > 0}
      >
        {skipped.map((d, i) => (
          <li key={`skip-${d.rowNumber}-${i}`} className="py-1.5 text-zinc-500">
            dòng {d.rowNumber ?? "?"} ·{" "}
            <code className="rounded bg-zinc-100 px-1 py-0.5 font-mono text-[11px] text-zinc-700">
              {d.shortcode ?? ""}
            </code>{" "}
            — <span className="text-amber-700">{d.note ?? ""}</span>
          </li>
        ))}
      </Group>
    </div>
  );
}

function Group({
  title,
  icon,
  show,
  children,
}: {
  title: string;
  icon?: ReactNode;
  show: boolean;
  children: ReactNode;
}) {
  if (!show) {
    return null;
  }
  return (
    <div>
      <div className="mb-1.5 flex items-center gap-1.5 text-xs font-bold uppercase tracking-wider text-zinc-700">
        {icon}
        <h4>{title}</h4>
      </div>
      <ul className="max-h-56 divide-y divide-zinc-100 overflow-y-auto rounded-lg border border-zinc-200/80 bg-white px-3 shadow-2xs">
        {children}
      </ul>
    </div>
  );
}
