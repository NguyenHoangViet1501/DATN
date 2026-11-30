"use client";

import type { ReactNode } from "react";
import { CircleAlert, CircleCheck, Download, Loader2 } from "lucide-react";
import { Button } from "@/components/ui/Button";

/** Mô tả ngắn + chip các cột bắt buộc + (tuỳ chọn) nút tải file mẫu — đầu mỗi form import. */
export function ImportIntro({
  description,
  columns,
  onDownloadTemplate,
}: {
  description: ReactNode;
  columns?: readonly string[];
  onDownloadTemplate?: () => void;
}) {
  return (
    <div className="flex flex-col gap-2">
      <p className="text-sm text-zinc-500">{description}</p>
      {columns || onDownloadTemplate ? (
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex flex-wrap items-center gap-1">
            {columns?.map((c) => (
              <code
                key={c}
                className="rounded bg-zinc-100 px-1.5 py-0.5 text-[11px] font-medium text-zinc-700"
              >
                {c}
              </code>
            ))}
          </div>
          {onDownloadTemplate ? (
            <Button
              variant="ghost"
              size="sm"
              leftIcon={<Download className="h-3.5 w-3.5 text-brand" />}
              onClick={onDownloadTemplate}
            >
              Tải file mẫu
            </Button>
          ) : null}
        </div>
      ) : null}
    </div>
  );
}

/** Màn hình chờ khi job đang chạy nền. */
export function ImportRunning({ message }: { message: string }) {
  return (
    <div className="flex flex-col items-center gap-2 py-8 text-center">
      <Loader2 className="h-6 w-6 animate-spin text-brand" />
      <p className="text-sm font-medium text-zinc-700">{message}</p>
      <p className="text-xs text-zinc-400">Vui lòng không đóng cửa sổ — trạng thái tự cập nhật.</p>
    </div>
  );
}

/** Banner kết quả: thành công (xanh) hoặc thất bại (đỏ). */
export function ImportBanner({
  tone,
  children,
}: {
  tone: "success" | "error";
  children: ReactNode;
}) {
  const isSuccess = tone === "success";
  const Icon = isSuccess ? CircleCheck : CircleAlert;
  return (
    <div
      className={
        "flex items-start gap-2 rounded-md p-3 text-sm " +
        (isSuccess
          ? "bg-emerald-50 text-emerald-800 ring-1 ring-emerald-100"
          : "bg-red-50 text-red-700 ring-1 ring-red-100")
      }
    >
      <Icon className="mt-0.5 h-4 w-4 shrink-0" />
      <div className="min-w-0 break-words">{children}</div>
    </div>
  );
}

export interface ImportStat {
  label: string;
  value: number;
  /** Tô màu nổi bật khi giá trị > 0 (vd số dòng bỏ qua → amber). */
  tone?: "default" | "positive" | "warning";
}

const TONE_CLASS: Record<NonNullable<ImportStat["tone"]>, string> = {
  default: "text-brand-navy",
  positive: "text-emerald-600",
  warning: "text-amber-600",
};

/** Lưới thẻ số liệu kết quả import. */
export function ImportStatGrid({ stats }: { stats: readonly ImportStat[] }) {
  return (
    <dl className="grid grid-cols-2 gap-2 sm:grid-cols-3">
      {stats.map((s) => {
        const tone = s.value > 0 ? (s.tone ?? "default") : "default";
        return (
          <div key={s.label} className="rounded-md border border-zinc-200 bg-white px-3 py-2">
            <dt className="text-xs text-zinc-500">{s.label}</dt>
            <dd className={`mt-0.5 text-sm font-semibold tabular-nums ${TONE_CLASS[tone]}`}>
              {s.value.toLocaleString("vi-VN")}
            </dd>
          </div>
        );
      })}
    </dl>
  );
}

/** Hàng nút cuối form, căn phải, có đường kẻ phía trên. */
export function ImportActions({ children }: { children: ReactNode }) {
  return <div className="flex flex-wrap justify-end gap-2 pt-1">{children}</div>;
}
