"use client";

import { MoreVertical } from "lucide-react";
import { useEffect, useRef, useState, type ReactNode } from "react";

/** 1 hành động trong menu 3 chấm. {@code danger} → chữ đỏ (hành động phá huỷ như xoá). */
export interface ActionMenuItem {
  key: string;
  label: string;
  icon?: ReactNode;
  onSelect: () => void;
  disabled?: boolean;
  danger?: boolean;
  /** Tooltip — dùng để giải thích vì sao mục đang bị disable. */
  title?: string;
}

/**
 * Menu "3 chấm" gom các hành động phụ của 1 dòng danh sách: bấm mở panel → chọn hành động → tự đóng.
 * Đóng khi bấm ra ngoài hoặc Escape (trả focus về nút mở, §2.12).
 *
 * <p>Mọi sự kiện chuột bên trong đều {@code stopPropagation} để không kích hoạt onClick của thẻ cha —
 * cần thiết khi cả dòng đã là vùng bấm (vd bấm dòng = mở chi tiết).
 */
export function ActionMenu({
  items,
  ariaLabel = "Hành động khác",
  disabled = false,
}: {
  items: readonly ActionMenuItem[];
  ariaLabel?: string;
  disabled?: boolean;
}) {
  const [open, setOpen] = useState(false);
  const ref = useRef<HTMLDivElement>(null);
  const triggerRef = useRef<HTMLButtonElement>(null);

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

  const handleKeyDown = (e: React.KeyboardEvent) => {
    if (e.key === "Escape") {
      e.stopPropagation();
      setOpen(false);
      triggerRef.current?.focus();
    }
  };

  return (
    <div
      ref={ref}
      className="relative shrink-0"
      onClick={(e) => e.stopPropagation()}
      onKeyDown={handleKeyDown}
    >
      <button
        ref={triggerRef}
        type="button"
        disabled={disabled}
        onClick={() => setOpen((o) => !o)}
        aria-haspopup="menu"
        aria-expanded={open}
        aria-label={ariaLabel}
        className="flex h-9 w-9 items-center justify-center rounded-lg border border-zinc-200 bg-white text-zinc-500 hover:border-zinc-300 hover:bg-zinc-50 hover:text-zinc-700 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand disabled:opacity-40"
      >
        <MoreVertical className="h-4 w-4" />
      </button>
      {open ? (
        <div
          role="menu"
          className="absolute right-0 z-50 mt-1 w-40 overflow-hidden rounded-lg border border-zinc-200 bg-white py-1 shadow-lg"
        >
          {items.map((item) => (
            <button
              key={item.key}
              type="button"
              role="menuitem"
              disabled={item.disabled ?? false}
              {...(item.title === undefined ? {} : { title: item.title })}
              onClick={() => {
                setOpen(false);
                item.onSelect();
              }}
              className={
                "flex w-full items-center gap-2 px-3 py-2 text-left text-sm font-medium disabled:cursor-not-allowed disabled:opacity-40 " +
                (item.danger === true
                  ? "text-red-600 hover:bg-red-50"
                  : "text-zinc-700 hover:bg-zinc-100")
              }
            >
              {item.icon === undefined ? null : (
                <span className="shrink-0" aria-hidden="true">
                  {item.icon}
                </span>
              )}
              {item.label}
            </button>
          ))}
        </div>
      ) : null}
    </div>
  );
}
