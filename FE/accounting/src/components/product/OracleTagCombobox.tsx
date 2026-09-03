"use client";

import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { createPortal } from "react-dom";

interface Props {
  tags: readonly string[];
  value: string;
  onChange: (value: string) => void;
  loading: boolean;
  error: string | null;
  /** Nhãn của lựa chọn "không lọc" — bỏ trống nếu tag là bắt buộc. */
  allLabel?: string;
}

/** Chiều cao tối đa của panel (search + list) — dùng để quyết định mở lên hay mở xuống. */
const PANEL_MAX_HEIGHT = 300;

interface PanelCoords {
  top: number;
  left: number;
  width: number;
}

/**
 * Dropdown chọn tag (xưởng) có ô tìm kiếm: bấm mở panel, gõ để lọc, chọn 1 tag; đóng khi bấm ra
 * ngoài hoặc nhấn Escape. Danh sách tag lấy từ Oracle nên có cả tag chưa lưu ở DB nội bộ.
 *
 * Panel render qua portal ở `document.body` với `position: fixed` để không bị dialog cha
 * (có `overflow-y-auto`) cắt mất — trước đây phải scroll trong popup mới thấy danh sách.
 */
export function OracleTagCombobox({ tags, value, onChange, loading, error, allLabel }: Props) {
  const [open, setOpen] = useState(false);
  const [search, setSearch] = useState("");
  const [coords, setCoords] = useState<PanelCoords | null>(null);
  const buttonRef = useRef<HTMLButtonElement>(null);
  const panelRef = useRef<HTMLDivElement>(null);

  const updateCoords = useCallback(() => {
    const button = buttonRef.current;
    if (!button) {
      return;
    }
    const rect = button.getBoundingClientRect();
    const spaceBelow = window.innerHeight - rect.bottom;
    const openUp = spaceBelow < PANEL_MAX_HEIGHT && rect.top > spaceBelow;
    setCoords({
      top: openUp ? Math.max(8, rect.top - PANEL_MAX_HEIGHT - 4) : rect.bottom + 4,
      left: Math.max(8, Math.min(rect.left, window.innerWidth - rect.width - 8)),
      width: rect.width,
    });
  }, []);

  useEffect(() => {
    if (!open) {
      return;
    }
    const isInside = (node: Node) =>
      Boolean(buttonRef.current?.contains(node)) || Boolean(panelRef.current?.contains(node));
    const onDocMouseDown = (e: MouseEvent) => {
      if (!isInside(e.target as Node)) {
        setOpen(false);
      }
    };
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        setOpen(false);
      }
    };
    // Panel dùng toạ độ tuyệt đối theo viewport nên phải bám lại nút khi trang/dialog scroll.
    const onReposition = () => updateCoords();
    document.addEventListener("mousedown", onDocMouseDown);
    document.addEventListener("keydown", onKeyDown);
    window.addEventListener("scroll", onReposition, true);
    window.addEventListener("resize", onReposition);
    return () => {
      document.removeEventListener("mousedown", onDocMouseDown);
      document.removeEventListener("keydown", onKeyDown);
      window.removeEventListener("scroll", onReposition, true);
      window.removeEventListener("resize", onReposition);
    };
  }, [open, updateCoords]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return q === "" ? tags : tags.filter((t) => t.toLowerCase().includes(q));
  }, [tags, search]);

  const toggle = () => {
    if (open) {
      setOpen(false);
      return;
    }
    setSearch("");
    updateCoords();
    setOpen(true);
  };

  const select = (tag: string) => {
    onChange(tag);
    setOpen(false);
    setSearch("");
  };

  const placeholder = allLabel ?? "— Chọn tag —";

  return (
    <div className="w-64">
      <button
        ref={buttonRef}
        type="button"
        aria-haspopup="listbox"
        aria-expanded={open}
        onClick={toggle}
        className="flex w-full items-center justify-between rounded-md border border-zinc-300 px-3 py-2 text-left focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
      >
        <span className={value ? "text-zinc-800" : "text-zinc-400"}>{value || placeholder}</span>
        <span aria-hidden="true" className="text-zinc-400">
          ▾
        </span>
      </button>
      {open && coords
        ? createPortal(
            <div
              ref={panelRef}
              style={{
                position: "fixed",
                top: coords.top,
                left: coords.left,
                width: coords.width,
                maxHeight: PANEL_MAX_HEIGHT,
              }}
              className="z-[9999] flex flex-col overflow-hidden rounded-md border border-zinc-200 bg-white shadow-lg"
            >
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
              <div className="min-h-0 flex-1 overflow-auto" role="listbox">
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
            </div>,
            document.body,
          )
        : null}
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
