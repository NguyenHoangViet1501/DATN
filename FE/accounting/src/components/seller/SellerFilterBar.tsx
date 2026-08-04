import { Calendar, Filter, X } from "lucide-react";
import { SearchBar } from "@/components/ui/SearchBar";
import { TIER_CONFIG } from "./SellerTierBadge";

interface SellerFilterBarProps {
  search: string;
  onSearchChange: (val: string) => void;
  tier: number | null;
  onTierChange: (val: number | null) => void;
  month: string;
  onMonthChange: (val: string) => void;
}

export function SellerFilterBar({
  search,
  onSearchChange,
  tier,
  onTierChange,
  month,
  onMonthChange,
}: SellerFilterBarProps) {
  return (
    <div className="flex flex-col gap-3 rounded-xl border border-zinc-200/80 bg-white p-3.5 shadow-2xs sm:flex-row sm:items-center sm:justify-between">
      <SearchBar
        value={search}
        onChange={onSearchChange}
        placeholder="Tìm Seller ID, Tên hoặc Email..."
        ariaLabel="Tìm seller theo ID, Tên hoặc Email"
        className="w-full sm:w-80 md:w-[340px]"
      />
      <div className="flex flex-wrap items-center gap-3">
        <div className="flex items-center gap-2">
          <Filter className="h-4 w-4 text-zinc-400 shrink-0" />
          <select
            value={tier ?? ""}
            onChange={(e) => {
              onTierChange(e.target.value === "" ? null : Number(e.target.value));
            }}
            aria-label="Lọc theo tier"
            className="rounded-lg border border-zinc-200 bg-white px-3 py-2 text-sm text-zinc-700 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/20 cursor-pointer"
          >
            <option value="">Tất cả Bậc Tier</option>
            {Object.entries(TIER_CONFIG).map(([key, item]) => (
              <option key={key} value={key}>
                {item.label}
              </option>
            ))}
          </select>
        </div>

        <div className="flex items-center gap-2 rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-sm text-zinc-700 shadow-2xs hover:border-zinc-300">
          <Calendar className="h-4 w-4 text-zinc-400 shrink-0" />
          <span className="text-xs text-zinc-500 font-medium">Tháng</span>
          <input
            type="month"
            value={month}
            onChange={(e) => onMonthChange(e.target.value)}
            aria-label="Lọc theo tháng hiệu lực"
            className="bg-transparent text-sm text-zinc-800 focus:outline-none cursor-pointer"
          />
          {month ? (
            <button
              type="button"
              onClick={() => onMonthChange("")}
              title="Xóa bộ lọc tháng"
              className="rounded-full p-0.5 text-zinc-400 hover:bg-zinc-100 hover:text-zinc-600"
            >
              <X className="h-3.5 w-3.5" />
            </button>
          ) : null}
        </div>
      </div>
    </div>
  );
}
