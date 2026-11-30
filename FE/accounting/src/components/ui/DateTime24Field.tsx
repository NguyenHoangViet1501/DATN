"use client";

import type { MouseEvent } from "react";
import { CalendarDays, Clock, X } from "lucide-react";
import { Select, type SelectOption } from "@/components/ui/Select";

function twoDigitOptions(count: number): readonly SelectOption<string>[] {
  return Array.from({ length: count }, (_, i) => {
    const v = String(i).padStart(2, "0");
    return { value: v, label: v };
  });
}

const HOURS = twoDigitOptions(24); // 00..23
const MINUTES = twoDigitOptions(60); // 00..59

/** "2026-11-27" → "27/11/2026" (hiển thị kiểu VN, không phụ thuộc locale trình duyệt). */
function formatDateVi(isoDate: string): string {
  const [y, m, d] = isoDate.split("-");
  return y && m && d ? `${d}/${m}/${y}` : isoDate;
}

/** Bấm vào ô ngày → mở lịch native (Chrome/Edge có showPicker; trình duyệt cũ vẫn gõ được). */
function openPicker(e: MouseEvent<HTMLInputElement>) {
  const input = e.currentTarget;
  if (typeof input.showPicker === "function") {
    input.showPicker();
  }
}

/**
 * Ô nhập ngày-giờ ÉP định dạng 24h (không phụ thuộc locale, không AM/PM), dạng 1 ô liền: phần ngày
 * (hiển thị dd/MM/yyyy, bấm mở lịch) + phần giờ (select Giờ 00–23 : Phút 00–59). value = ISO
 * `YYYY-MM-DDTHH:mm` ("" nếu chưa chọn ngày). Chọn ngày mà chưa đụng giờ → mặc định 00:00. Field
 * không bắt buộc có nút xoá.
 *
 * <p>Dùng chung cho các form có cửa sổ hiệu lực theo mốc thời gian (import bảng giá, import thuế
 * nhập khẩu) để các nơi nhập giống hệt nhau.
 */
export function DateTime24Field({
  label,
  required = false,
  value,
  onChange,
}: {
  label: string;
  required?: boolean;
  value: string;
  onChange: (v: string) => void;
}) {
  const [datePart = "", timePart = ""] = value ? value.split("T") : [];
  const hh = timePart.slice(0, 2) || "00";
  const mm = timePart.slice(3, 5) || "00";
  const emit = (date: string, hour: string, minute: string) =>
    onChange(date ? `${date}T${hour}:${minute}` : "");

  return (
    <div className="flex flex-col gap-1 text-sm">
      <span className="font-medium text-zinc-700">
        {label}
        {required ? <span className="text-red-600"> *</span> : null}
      </span>
      <div className="flex items-stretch rounded-md border border-zinc-300 bg-white transition focus-within:border-brand focus-within:ring-1 focus-within:ring-brand">
        <div className="relative flex min-w-0 flex-1 items-center gap-2 px-3">
          <CalendarDays className="h-4 w-4 shrink-0 text-zinc-400" />
          <span className={"truncate " + (datePart ? "text-zinc-800" : "text-zinc-400")}>
            {datePart ? formatDateVi(datePart) : "Chọn ngày"}
          </span>
          {/* Input date thật phủ trong suốt lên vùng ngày → bấm đâu cũng mở lịch, vẫn dùng được bàn phím. */}
          <input
            type="date"
            aria-label={`${label} - ngày`}
            value={datePart}
            onClick={openPicker}
            onChange={(e) => emit(e.target.value, hh, mm)}
            className="absolute inset-0 h-full w-full cursor-pointer opacity-0"
          />
        </div>
        {!required && datePart ? (
          <button
            type="button"
            aria-label={`Xoá ${label.toLowerCase()}`}
            onClick={() => onChange("")}
            className="flex items-center px-1.5 text-zinc-400 hover:text-zinc-700"
          >
            <X className="h-3.5 w-3.5" />
          </button>
        ) : null}
        <div className="flex items-center border-l border-zinc-200 pl-3 pr-2">
          <Clock className="mr-1 h-4 w-4 shrink-0 text-zinc-400" />
          <Select
            variant="bare"
            ariaLabel={`${label} - giờ`}
            value={hh}
            onChange={(h) => emit(datePart, h, mm)}
            options={HOURS}
            className="tabular-nums"
          />
          <span className="text-zinc-400">:</span>
          <Select
            variant="bare"
            ariaLabel={`${label} - phút`}
            value={mm}
            onChange={(m) => emit(datePart, hh, m)}
            options={MINUTES}
            className="tabular-nums"
          />
        </div>
      </div>
    </div>
  );
}
