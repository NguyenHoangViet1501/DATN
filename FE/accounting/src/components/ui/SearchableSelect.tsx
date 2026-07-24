"use client";

import { useEffect, useMemo, useRef, useState } from "react";

/**
 * Dropdown chọn 1 giá trị có Ô TÌM KIẾM (combobox): bấm mở panel → gõ để lọc → chọn. Đóng khi bấm ra
 * ngoài. Nếu truyền {@code allLabel} sẽ có 1 mục "tất cả" ứng với value rỗng. Dùng cho các bộ lọc có
 * danh sách dài (vd invoice no., tag...).
 */
export function SearchableSelect({
  value,
  onChange,
  options,
  allLabel,
  placeholder = "— Chọn —",
  searchPlaceholder = "Tìm...",
  loading = false,
  disabled = false,
  widthClass = "w-56",
}: {
  value: string;
  onChange: (v: string) => void;
  options: readonly string[];
  /** Có truyền → thêm mục "tất cả" (value ""). */
  allLabel?: string;
  placeholder?: string;
  searchPlaceholder?: string;
  loading?: boolean;
  disabled?: boolean;
  widthClass?: string;
}) {
  const [open, setOpen] = useState(false);
  const [search, setSearch] = useState("");
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) {
      return;
    }
    const onDoc = (e: MouseEvent) => {
      if (ref.current && !ref.current.contains(e.target as Node)) {
        setOpen(false);
      }
    };
    document.addEventListener("mousedown", onDoc);
    return () => document.removeEventListener("mousedown", onDoc);
  }, [open]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return q === "" ? options : options.filter((o) => o.toLowerCase().includes(q));
  }, [options, search]);

  const select = (v: string) => {
    onChange(v);
    setOpen(false);
    setSearch("");
  };

  return (
    <div ref={ref} className={"relative " + widthClass}>
      <button
        type="button"
        disabled={disabled}
        onClick={() => setOpen((o) => !o)}
        className="flex w-full items-center justify-between rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-xs text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none disabled:opacity-50"
      >
        <span className={"truncate " + (value ? "text-zinc-800" : "text-zinc-400")}>
          {value || allLabel || placeholder}
        </span>
        <span className="ml-2 shrink-0 text-zinc-400">▾</span>
      </button>
      {open ? (
        <div className="absolute z-50 mt-1 w-full rounded-lg border border-zinc-200 bg-white shadow-lg">
          <div className="p-1.5">
            <input
              type="text"
              autoFocus
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder={searchPlaceholder}
              className="w-full rounded border border-zinc-300 px-2 py-1 text-xs focus:border-brand focus:outline-none"
            />
          </div>
          <div className="max-h-56 overflow-auto pb-1">
            {allLabel !== undefined ? (
              <button
                type="button"
                onClick={() => select("")}
                className={
                  "block w-full px-3 py-1.5 text-left text-xs hover:bg-brand/10 " +
                  (value === "" ? "bg-brand/5 font-medium text-brand" : "text-zinc-600")
                }
              >
                {allLabel}
              </button>
            ) : null}
            {loading ? (
              <p className="px-3 py-2 text-xs text-zinc-500">Đang tải...</p>
            ) : filtered.length === 0 ? (
              <p className="px-3 py-2 text-xs text-zinc-500">Không có kết quả.</p>
            ) : (
              filtered.map((o) => (
                <button
                  key={o}
                  type="button"
                  onClick={() => select(o)}
                  className={
                    "block w-full truncate px-3 py-1.5 text-left text-xs hover:bg-brand/10 " +
                    (o === value ? "bg-brand/5 font-medium text-brand" : "text-zinc-700")
                  }
                >
                  {o}
                </button>
              ))
            )}
          </div>
        </div>
      ) : null}
    </div>
  );
}
