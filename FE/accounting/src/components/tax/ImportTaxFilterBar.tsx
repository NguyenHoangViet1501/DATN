import { Calendar, Filter, X } from "lucide-react";
import { SearchBar } from "@/components/ui/SearchBar";

interface ImportTaxFilterBarProps {
  search: string;
  onSearchChange: (val: string) => void;
  tag: string;
  onTagChange: (val: string) => void;
  tags: string[];
  /** Mốc xem thuế (yyyy-MM-dd); rỗng = hôm nay. Bỏ 2 prop này thì ô ngày không hiện. */
  date?: string;
  onDateChange?: (val: string) => void;
}

export function ImportTaxFilterBar({
  search,
  onSearchChange,
  tag,
  onTagChange,
  tags,
  date,
  onDateChange,
}: ImportTaxFilterBarProps) {
  return (
    <div className="flex flex-col gap-3 rounded-xl border border-zinc-200/80 bg-white p-3.5 shadow-2xs sm:flex-row sm:items-center sm:justify-between">
      <SearchBar
        value={search}
        onChange={onSearchChange}
        placeholder="Tìm theo Tên sản phẩm, Shortcode hoặc SKU..."
        ariaLabel="Tìm theo tên sản phẩm, shortcode hoặc SKU"
        className="w-full sm:max-w-sm"
      />
      <div className="flex flex-wrap items-center gap-3">
        <div className="flex items-center gap-2">
          <Filter className="h-4 w-4 text-zinc-400 shrink-0" />
          <select
            value={tag}
            onChange={(e) => onTagChange(e.target.value)}
            aria-label="Lọc theo tag (location)"
            className="rounded-lg border border-zinc-200 bg-white px-3 py-2 text-sm text-zinc-700 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/20 cursor-pointer"
          >
            <option value="">Tất cả Location Tag</option>
            {tags.map((t) => (
              <option key={t} value={t}>
                {t}
              </option>
            ))}
          </select>
        </div>

        {onDateChange !== undefined ? (
          <div className="flex items-center gap-2 rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-sm text-zinc-700 shadow-2xs hover:border-zinc-300">
            <Calendar className="h-4 w-4 text-zinc-400 shrink-0" />
            <span className="text-xs text-zinc-500 font-medium whitespace-nowrap">Thuế ngày</span>
            <input
              type="date"
              value={date ?? ""}
              onChange={(e) => onDateChange(e.target.value)}
              aria-label="Xem mức thuế nhập khẩu hiệu lực vào ngày"
              className="bg-transparent text-sm text-zinc-800 focus:outline-none cursor-pointer"
            />
            {date ? (
              <button
                type="button"
                onClick={() => onDateChange("")}
                title="Về ngày hôm nay"
                className="rounded-full p-0.5 text-zinc-400 hover:bg-zinc-100 hover:text-zinc-600"
              >
                <X className="h-3.5 w-3.5" />
              </button>
            ) : null}
          </div>
        ) : null}
      </div>
    </div>
  );
}
