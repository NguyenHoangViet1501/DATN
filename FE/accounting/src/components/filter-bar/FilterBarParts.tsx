"use client";

import type { ReactNode } from "react";
import { Calendar, Filter, Search, X } from "lucide-react";
import { Button } from "@/components/ui/Button";

/**
 * Các mảnh dựng thanh công cụ / bộ lọc của trang chi tiết đối soát (doanh thu + giá vốn): khung 2
 * tầng (thanh thao tác ở trên, bộ lọc nền xám ở dưới), ô tìm, chip khoảng ngày, nút xoá lọc, tổng
 * số. Gom 1 chỗ để các tab nhìn y hệt nhau và trang chính không phình thêm markup.
 */

/** Khung 2 tầng: {@code toolbar} ở trên, {@code filters} nền xám nhạt ở dưới. */
export function FilterCard({ toolbar, filters }: { toolbar: ReactNode; filters: ReactNode }) {
  return (
    <div className="rounded-xl border border-zinc-200/80 bg-white shadow-2xs">
      <div className="flex flex-wrap items-center justify-between gap-3 p-3.5">{toolbar}</div>
      <div className="flex flex-wrap items-center justify-between gap-3 rounded-b-xl border-t border-zinc-200/70 bg-zinc-50/80 px-3.5 py-2.5">
        {filters}
      </div>
    </div>
  );
}

/** Khung 1 tầng (tab báo cáo): bộ lọc bên trái, tổng số + nút bên phải. */
export function FilterRow({ children }: { children: ReactNode }) {
  return (
    <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-zinc-200/80 bg-white p-3.5 shadow-2xs">
      {children}
    </div>
  );
}

/** Nhãn "Bộ lọc:" + vạch ngăn, đứng đầu hàng bộ lọc. */
export function FilterLabel() {
  return (
    <>
      <span className="inline-flex items-center gap-1.5 text-xs font-semibold text-zinc-600">
        <Filter className="h-3.5 w-3.5 text-brand" />
        <span>Bộ lọc:</span>
      </span>
      <div className="hidden h-4 w-px bg-zinc-300/80 sm:block" />
    </>
  );
}

/** Ô tìm kiếm gọn có icon kính lúp + nút xoá. */
export function ToolbarSearch({
  id,
  value,
  onChange,
  placeholder,
  ariaLabel,
  className = "w-64 sm:w-72",
}: {
  id: string;
  value: string;
  onChange: (value: string) => void;
  placeholder: string;
  ariaLabel?: string;
  className?: string;
}) {
  return (
    <div className={`relative flex items-center ${className}`}>
      <Search className="pointer-events-none absolute left-3 h-3.5 w-3.5 text-zinc-400" />
      <input
        id={id}
        type="search"
        value={value}
        onChange={(e) => onChange(e.target.value)}
        placeholder={placeholder}
        aria-label={ariaLabel ?? placeholder}
        className="w-full rounded-lg border border-zinc-200 bg-zinc-50/50 py-1.5 pl-8.5 pr-8 text-xs text-zinc-800 shadow-2xs transition-colors hover:border-zinc-300 hover:bg-white focus:border-brand focus:bg-white focus:outline-none [&::-webkit-search-cancel-button]:hidden"
      />
      {value ? (
        <button
          type="button"
          aria-label={`Xoá ${ariaLabel ?? placeholder}`}
          onClick={() => onChange("")}
          className="absolute right-2.5 text-zinc-400 hover:text-zinc-600"
        >
          <X className="h-3.5 w-3.5" />
        </button>
      ) : null}
    </div>
  );
}

/** Chip lọc khoảng ngày (mặc định "Payment date:"), 2 ô ngày nằm gọn trong 1 khung. */
export function DateRangeChip({
  from,
  to,
  onFromChange,
  onToChange,
  idPrefix,
  label = "Payment date:",
  muted = false,
}: {
  from: string;
  to: string;
  onFromChange: (value: string) => void;
  onToChange: (value: string) => void;
  /** Tiền tố id/aria cho 2 ô ngày (vd "seller", "factory"). */
  idPrefix: string;
  label?: string;
  /** Nền xám nhạt (dùng khi chip nằm trên nền trắng). */
  muted?: boolean;
}) {
  const inputClass = "cursor-pointer bg-transparent font-medium text-zinc-800 focus:outline-none";
  return (
    <div
      className={
        "inline-flex items-center gap-1.5 rounded-lg border border-zinc-200 px-2.5 py-1 text-xs shadow-2xs transition-colors hover:border-zinc-300 " +
        (muted ? "bg-zinc-50/70" : "bg-white")
      }
    >
      <Calendar className="h-3.5 w-3.5 shrink-0 text-zinc-400" />
      <span className="shrink-0 font-medium text-zinc-500">{label}</span>
      <input
        id={`${idPrefix}-date-from`}
        type="date"
        aria-label={`Từ ngày (${idPrefix})`}
        value={from}
        max={to || undefined}
        onChange={(e) => onFromChange(e.target.value)}
        className={inputClass}
      />
      <span className="text-zinc-400">→</span>
      <input
        id={`${idPrefix}-date-to`}
        type="date"
        aria-label={`Đến ngày (${idPrefix})`}
        value={to}
        min={from || undefined}
        onChange={(e) => onToChange(e.target.value)}
        className={inputClass}
      />
    </div>
  );
}

/** Nút xoá lọc dạng ghost, hover chuyển đỏ. */
export function ClearFilterButton({
  onClick,
  label = "Xoá bộ lọc",
}: {
  onClick: () => void;
  label?: string;
}) {
  return (
    <Button
      variant="ghost"
      size="sm"
      leftIcon={<X className="h-3.5 w-3.5 text-zinc-400" />}
      onClick={onClick}
      className="text-xs text-zinc-500 hover:bg-red-50 hover:text-red-600"
    >
      {label}
    </Button>
  );
}

/** "Tổng cộng: N <đơn vị>" ở cuối hàng bộ lọc. */
export function TotalCount({ value, unit }: { value: number; unit: string }) {
  return (
    <div className="shrink-0 text-xs font-medium text-zinc-500">
      Tổng cộng:{" "}
      <span className="font-semibold text-zinc-800">{value.toLocaleString("vi-VN")}</span> {unit}
    </div>
  );
}
