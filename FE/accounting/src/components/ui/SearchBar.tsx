import { Search, X } from "lucide-react";
import type { ChangeEvent } from "react";

interface SearchBarProps {
  value: string;
  onChange: (value: string) => void;
  placeholder?: string;
  ariaLabel?: string;
  className?: string;
}

/** Ô tìm kiếm tích hợp icon Search & nút Clear X. */
export function SearchBar({
  value,
  onChange,
  placeholder = "Tìm kiếm...",
  ariaLabel = "Tìm kiếm",
  className = "",
}: SearchBarProps) {
  const handleChange = (e: ChangeEvent<HTMLInputElement>) => {
    onChange(e.target.value);
  };

  return (
    <div className={`relative flex items-center ${className}`}>
      <Search className="pointer-events-none absolute left-3 h-4 w-4 text-zinc-400 shrink-0" />
      <input
        type="text"
        value={value}
        onChange={handleChange}
        placeholder={placeholder}
        aria-label={ariaLabel}
        className="w-full truncate h-9 rounded-lg border border-zinc-200 bg-white py-0 pl-9 pr-8 text-sm text-zinc-800 placeholder:text-zinc-400 placeholder:truncate transition-colors shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/20"
      />
      {value ? (
        <button
          type="button"
          onClick={() => onChange("")}
          aria-label="Xóa nội dung tìm kiếm"
          className="absolute right-2.5 rounded-full p-0.5 text-zinc-400 transition-colors hover:bg-zinc-100 hover:text-zinc-600"
        >
          <X className="h-3.5 w-3.5" />
        </button>
      ) : null}
    </div>
  );
}
