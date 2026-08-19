"use client";

import { Download } from "lucide-react";
import { Tier6DiffTable } from "@/components/product/Tier6DiffTable";
import { downloadTier6DiffCsv } from "@/features/product/lib/tier6-diff-csv";
import type { Tier6DiffPreview } from "@/features/product/schemas/tier6-oracle-schema";

interface Props {
  preview: Tier6DiffPreview;
}

/**
 * Khối xem trước: 4 con số tổng hợp (luôn đầy đủ, kể cả khi Oracle trả hơn 20k dòng) rồi tới bảng
 * chi tiết của 3 nhóm đáng xem. Nhóm "giữ nguyên" cố ý chỉ hiện SỐ ĐẾM — liệt kê hàng chục nghìn
 * dòng không đổi gì không giúp ai quyết định có bấm cập nhật hay không.
 */
export function Tier6PreviewSummary({ preview }: Props) {
  const nothingToDo = preview.changed === 0 && preview.added === 0;

  return (
    <div className="flex min-h-0 flex-col gap-3">
      <dl className="grid grid-cols-2 gap-2 sm:grid-cols-4">
        <Stat label="Đổi giá" value={preview.changed} tone="brand" />
        <Stat label="Thêm mới" value={preview.added} tone="brand" />
        <Stat label="Giữ nguyên" value={preview.unchanged} tone="muted" />
        <Stat label="SKU không khớp" value={preview.skuNotFound} tone="warn" />
      </dl>

      <p className="text-sm text-zinc-600">
        Oracle trả <b>{preview.rowsTotal.toLocaleString("vi-VN")}</b> dòng (
        {preview.skusTotal.toLocaleString("vi-VN")} SKU)
        {preview.rowsSkipped > 0
          ? `, bỏ qua ${preview.rowsSkipped.toLocaleString("vi-VN")} dòng thiếu SKU/giá`
          : ""}
        .{" "}
        {preview.truncated
          ? "Danh sách chênh lệch quá dài nên đã cắt bớt khi hiển thị — job cập nhật vẫn xử lý đủ."
          : ""}
      </p>

      {nothingToDo ? (
        <p className="rounded-md bg-amber-50 p-3 text-sm text-amber-700">
          Không có variant nào cần đổi hay thêm giá tier 6 — giá trong hệ thống đã khớp Oracle.
        </p>
      ) : null}

      {preview.rows.length > 0 ? (
        <>
          <div className="flex justify-end">
            <button
              type="button"
              onClick={() => downloadTier6DiffCsv(preview.rows, "chenh-lech-gia-tier6.csv")}
              className="inline-flex items-center gap-1.5 rounded-md border border-zinc-300 px-3 py-1.5 text-sm font-medium text-zinc-700 hover:bg-zinc-100"
            >
              <Download className="h-4 w-4" />
              Tải CSV chênh lệch
            </button>
          </div>
          <Tier6DiffTable
            rows={preview.rows}
            counts={{
              CHANGED: preview.changed,
              ADDED: preview.added,
              SKU_NOT_FOUND: preview.skuNotFound,
            }}
          />
        </>
      ) : null}
    </div>
  );
}

const TONE_CLASSES = {
  brand: "border-orange-200 bg-orange-50 text-brand",
  muted: "border-zinc-200 bg-zinc-50 text-zinc-600",
  warn: "border-amber-200 bg-amber-50 text-amber-700",
} as const;

function Stat({
  label,
  value,
  tone,
}: {
  label: string;
  value: number;
  tone: keyof typeof TONE_CLASSES;
}) {
  return (
    <div className={`rounded-lg border px-3 py-2 ${TONE_CLASSES[tone]}`}>
      <dt className="text-xs font-medium">{label}</dt>
      <dd className="text-lg font-bold">{value.toLocaleString("vi-VN")}</dd>
    </div>
  );
}
