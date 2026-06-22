"use client";

import { type ReactNode, useState } from "react";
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

const STATUS_BADGE: Record<ProductUpdateStatus, { label: string; cls: string }> = {
  SUCCEEDED: { label: "Thành công", cls: "bg-green-50 text-green-700" },
  FAILED: { label: "Thất bại", cls: "bg-red-50 text-red-700" },
  RUNNING: { label: "Đang chạy", cls: "bg-amber-50 text-amber-700" },
  PENDING: { label: "Chờ xử lý", cls: "bg-zinc-100 text-zinc-600" },
};

/** 1 bản ghi update sản phẩm: thanh tóm tắt + dropdown chi tiết từng thay đổi (lazy fetch). */
export function ProductUpdateHistoryRow({ job }: { job: ProductUpdateJob }) {
  const [open, setOpen] = useState(false);
  // Lazy: chỉ fetch chi tiết khi mở dropdown.
  const detailQuery = useProductUpdateJobDetail(open ? job.jobId : null);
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
              {job.rowsTotal} dòng · {job.variantsCreated} tạo · {job.variantsUpdated} sửa SKU ·{" "}
              {job.variantsUnchanged} giữ nguyên · {job.locationsUpdated} location đổi ·{" "}
              {job.rowsSkipped} bỏ qua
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

function DetailGroups({
  details,
  job,
}: {
  details: readonly ProductUpdateDetail[];
  job: ProductUpdateJob;
}) {
  if (job.status === "FAILED") {
    return <p className="text-sm text-red-700">Lỗi: {job.errorMessage ?? "Không rõ"}</p>;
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
    return <p className="text-sm text-zinc-500">Không có thay đổi nào được ghi lại.</p>;
  }

  return (
    <div className="flex flex-col gap-3 text-sm">
      <Group title={`Đổi SKU (${skuUpdated.length})`} show={skuUpdated.length > 0}>
        {skuUpdated.map((d, i) => (
          <li key={`sku-${d.variantId}-${i}`} className="py-1 text-zinc-600">
            <code className="text-xs text-brand">{d.shortcode ?? ""}</code>{" "}
            <span className="text-zinc-400">(dòng {d.rowNumber ?? "?"})</span> ·{" "}
            <span className="font-mono text-xs text-zinc-400 line-through">{d.oldValue ?? ""}</span>{" "}
            → <span className="font-mono text-xs text-brand-navy">{d.newValue ?? ""}</span>
          </li>
        ))}
      </Group>
      <Group title={`Variant tạo mới (${created.length})`} show={created.length > 0}>
        {created.map((d, i) => (
          <li key={`new-${d.variantId}-${i}`} className="py-1 text-zinc-600">
            <code className="text-xs text-brand">{d.shortcode ?? ""}</code> ·{" "}
            <span className="font-mono text-xs">{d.sku ?? ""}</span>{" "}
            <span className="text-zinc-400">· {d.locationId ?? ""}</span>
          </li>
        ))}
      </Group>
      <Group title={`Variant xoá (${deleted.length})`} show={deleted.length > 0}>
        {deleted.map((d, i) => (
          <li key={`del-${d.variantId}-${i}`} className="py-1 text-zinc-600">
            <code className="text-xs text-rose-600">{d.shortcode ?? ""}</code> ·{" "}
            <span className="font-mono text-xs">{d.sku ?? ""}</span>{" "}
            <span className="text-zinc-400">· {d.note ?? ""}</span>
          </li>
        ))}
      </Group>
      <Group title={`Location thay đổi (${locUpdated.length})`} show={locUpdated.length > 0}>
        {locUpdated.map((d, i) => (
          <li key={`loc-${d.locationId}-${d.field}-${i}`} className="py-1 text-zinc-600">
            <span className="text-zinc-500">{d.locationId ?? ""}</span> · {d.field ?? ""}:{" "}
            <span className="text-zinc-400 line-through">{d.oldValue ?? "(trống)"}</span> →{" "}
            <span className="text-brand-navy">{d.newValue ?? ""}</span>
          </li>
        ))}
      </Group>
      <Group title={`Location tạo mới (${locCreated.length})`} show={locCreated.length > 0}>
        {locCreated.map((d, i) => (
          <li key={`loccr-${d.locationId}-${i}`} className="py-1 text-zinc-600">
            {d.locationId ?? ""} — {d.newValue ?? ""}
          </li>
        ))}
      </Group>
      <Group title={`Product tạo mới (${productCreated.length})`} show={productCreated.length > 0}>
        {productCreated.map((d, i) => (
          <li key={`prod-${d.shortcode}-${i}`} className="py-1 text-zinc-600">
            <code className="text-xs text-brand">{d.shortcode ?? ""}</code> — {d.newValue ?? ""}
          </li>
        ))}
      </Group>
      <Group title={`Category tạo mới (${categoryCreated.length})`} show={categoryCreated.length > 0}>
        {categoryCreated.map((d, i) => (
          <li key={`cat-${i}`} className="py-1 text-zinc-600">
            {d.newValue ?? ""}
          </li>
        ))}
      </Group>
      <Group title={`Dòng bỏ qua (${skipped.length})`} show={skipped.length > 0}>
        {skipped.map((d, i) => (
          <li key={`skip-${d.rowNumber}-${i}`} className="py-1 text-zinc-500">
            dòng {d.rowNumber ?? "?"} · {d.shortcode ?? ""} — {d.note ?? ""}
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
