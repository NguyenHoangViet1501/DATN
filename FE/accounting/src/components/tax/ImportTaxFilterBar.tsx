import { Filter } from "lucide-react";
import { SearchBar } from "@/components/ui/SearchBar";

interface ImportTaxFilterBarProps {
  search: string;
  onSearchChange: (val: string) => void;
  tag: string;
  onTagChange: (val: string) => void;
  tags: string[];
}

export function ImportTaxFilterBar({
  search,
  onSearchChange,
  tag,
  onTagChange,
  tags,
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
      <div className="flex items-center gap-2">
        <Filter className="h-4 w-4 text-zinc-400 shrink-0" />
        <select
          value={tag}
          onChange={(e) => onTagChange(e.target.value)}
          aria-label="Lọc theo tag (location)"
          className="rounded-lg border border-zinc-200 bg-white px-3 py-2 text-sm text-zinc-700 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/20"
        >
          <option value="">Tất cả Location Tag</option>
          {tags.map((t) => (
            <option key={t} value={t}>
              {t}
            </option>
          ))}
        </select>
      </div>
    </div>
  );
}
