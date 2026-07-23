"use client";

import { Calendar, FileSpreadsheet } from "lucide-react";

interface SaleReportTabsProps {
  mode: "DATE_RANGE" | "PACKAGE_IDS";
  onSelectMode: (mode: "DATE_RANGE" | "PACKAGE_IDS") => void;
}

/** Tab chuyển đổi chế độ lọc Sale Report dạng Pill Segmented Control với icons. */
export function SaleReportTabs({ mode, onSelectMode }: SaleReportTabsProps) {
  return (
    <div className="inline-flex flex-wrap items-center gap-1 rounded-xl border border-zinc-200/80 bg-zinc-100/80 p-1 shadow-2xs">
      <button
        type="button"
        onClick={() => onSelectMode("DATE_RANGE")}
        className={
          "flex items-center gap-2 rounded-lg px-3.5 py-2 text-xs font-semibold transition-all " +
          (mode === "DATE_RANGE"
            ? "bg-white text-brand shadow-xs"
            : "text-zinc-600 hover:text-zinc-900")
        }
      >
        <Calendar className={"h-3.5 w-3.5 " + (mode === "DATE_RANGE" ? "text-brand" : "text-zinc-500")} />
        <span>Theo khoảng ngày</span>
      </button>

      <button
        type="button"
        onClick={() => onSelectMode("PACKAGE_IDS")}
        className={
          "flex items-center gap-2 rounded-lg px-3.5 py-2 text-xs font-semibold transition-all " +
          (mode === "PACKAGE_IDS"
            ? "bg-white text-brand shadow-xs"
            : "text-zinc-600 hover:text-zinc-900")
        }
      >
        <FileSpreadsheet className={"h-3.5 w-3.5 " + (mode === "PACKAGE_IDS" ? "text-brand" : "text-zinc-500")} />
        <span>Theo Package ID (File Excel)</span>
      </button>
    </div>
  );
}
