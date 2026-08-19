"use client";

import { useEffect, useMemo, useRef, useState } from "react";

interface Props {
  tags: readonly string[];
  value: string;
  onChange: (value: string) => void;
  loading: boolean;
  error: string | null;
  /** Nhãn của lựa chọn "không lọc" — bỏ trống nếu tag là bắt buộc. */
  allLabel?: string;
}

/**
 * Dropdown chọn tag (xưởng) có ô tìm kiếm: bấm mở panel, gõ để lọc, chọn 1 tag; đóng khi bấm ra
 * ngoài hoặc nhấn Escape. Danh sách tag lấy từ Oracle nên có cả tag chưa lưu ở DB nội bộ.
 */
export function OracleTagCombobox({
  tags,
  value,
  onChange,
  loading,
  error,
  allLabel,
}: Props) {
  const [open, setOpen] = useState(false);
  const [search, setSearch] = useState("");
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) {
      return;
    }
    const onDocMouseDown = (e: MouseEvent) => {
      if (ref.current && !ref.current.contains(e.target as Node)) {
        setOpen(false);
      }
    };
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        setOpen(false);
      }
    };
    document.addEventListener("mousedown", onDocMouseDown);
    document.addEventListener("keydown", onKeyDown);
    return () => {
      document.removeEventListener("mousedown", onDocMouseDown);
      document.removeEventListener("keydown", onKeyDown);
    };
  }, [open]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return q === "" ? tags : tags.filter((t) => t.toLowerCase().includes(q));
  }, [tags, search]);

  const select = (tag: string) => {
    onChange(tag);
    setOpen(false);
    setSearch("");
  };

  const placeholder = allLabel ?? "— Chọn tag —";

  return (
    <div ref={ref} className="relative w-64">
      <button
        type="button"
        aria-haspopup="listbox"
        aria-expanded={open}
        onClick={() => setOpen((o) => !o)}
        className="flex w-full items-center justify-between rounded-md border border-zinc-300 px-3 py-2 text-left focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
      >
        <span className={value ? "text-zinc-800" : "text-zinc-400"}>{value || placeholder}</span>
        <span aria-hidden="true" className="text-zinc-400">
          ▾
        </span>
      </button>
      {open ? (
        <div className="absolute z-10 mt-1 w-full rounded-md border border-zinc-200 bg-white shadow-lg">
          <div className="p-2">
            <input
              type="search"
              autoFocus
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Tìm tag..."
              aria-label="Tìm tag xưởng"
              className="w-full rounded border border-zinc-300 px-2 py-1.5 text-sm focus:border-brand focus:outline-none"
            />
          </div>
          <div className="max-h-56 overflow-auto" role="listbox">
            {allLabel ? (
              <TagOption label={allLabel} selected={value === ""} onSelect={() => select("")} />
            ) : null}
            {loading ? (
              <p className="px-3 py-2 text-sm text-zinc-500">Đang tải tag từ Oracle...</p>
            ) : error ? (
              <p className="px-3 py-2 text-sm text-red-600">{error}</p>
            ) : filtered.length === 0 ? (
              <p className="px-3 py-2 text-sm text-zinc-500">Không có tag khớp.</p>
            ) : (
              filtered.map((tag) => (
                <TagOption
                  key={tag}
                  label={tag}
                  selected={tag === value}
                  onSelect={() => select(tag)}
                />
              ))
            )}
          </div>
        </div>
      ) : null}
    </div>
  );
}

function TagOption({
  label,
  selected,
  onSelect,
}: {
  label: string;
  selected: boolean;
  onSelect: () => void;
}) {
  return (
    <button
      type="button"
      role="option"
      aria-selected={selected}
      onClick={onSelect}
      className={`block w-full px-3 py-1.5 text-left text-sm hover:bg-brand/10 ${
        selected ? "bg-brand/5 font-medium text-brand" : "text-zinc-700"
      }`}
    >
      {label}
    </button>
  );
}
