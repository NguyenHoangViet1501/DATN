"use client";

import { ChevronDown } from "lucide-react";
import { useCallback, useMemo, useRef, useState, type ReactNode } from "react";
import {
  FilterSelectPanel,
  panelCoordsFor,
  type FilterSelectCoords,
  type FilterSelectItem,
} from "./FilterSelectPanel";
import { usePopoverDismiss } from "./use-popover-dismiss";

export type FilterSelectOption = FilterSelectItem;

export interface FilterSelectProps {
  value: string;
  onChange: (value: string) => void;
  options: readonly (string | FilterSelectOption)[];
  labelPrefix?: string | undefined;
  icon?: ReactNode | undefined;
  allLabel?: string | undefined;
  placeholder?: string | undefined;
  searchable?: boolean | undefined;
  searchPlaceholder?: string | undefined;
  className?: string | undefined;
  buttonClassName?: string | undefined;
  panelClassName?: string | undefined;
  align?: "left" | "right" | undefined;
  ariaLabel?: string | undefined;
  disabled?: boolean | undefined;
  fullWidth?: boolean | undefined;
}

/**
 * Dropdown chọn bộ lọc tuỳ chỉnh, thay thế thẻ &lt;select&gt; mặc định của trình duyệt: nhãn
 * prefix, icon, chấm màu trạng thái, tìm kiếm nhanh và dấu check ở mục đang chọn.
 *
 * <p>Bàn phím hỗ trợ ở mức: Tab tới nút, Enter/Space mở, <b>Escape</b> đóng và trả con trỏ về nút.
 * CHƯA có điều hướng bằng phím mũi tên giữa các mục — ghi rõ ở đây để khỏi hiểu nhầm là đã đủ
 * WCAG (§2.12); muốn đủ thì phải thêm roving focus, không phải chỉ đổi comment.
 *
 * <p>Panel render qua portal ra {@code document.body} (xem {@link FilterSelectPanel}) nên KHÔNG bị
 * khối cha có overflow xén. Đổi lại toạ độ chỉ đúng tại thời điểm mở → cuộn hoặc đổi kích thước
 * cửa sổ thì đóng panel, giống dropdown lọc cột ở bảng Check detail.
 *
 * <p>Mọi thay đổi state đều nằm trong event handler, KHÔNG đặt trong effect: setState đồng bộ
 * trong effect gây cascading render và bị ESLint (react-hooks/set-state-in-effect) chặn.
 *
 * <p><b>Ranh giới với {@code SearchableSelect}</b>: cái kia dành cho danh sách DÀI (cắt bớt số mục
 * render, khớp theo keywords như email) — vd chọn seller, chọn invoice no. ở màn hình cũ. Component
 * này là chip lọc gọn trên thanh bộ lọc. Không chuyển đổi qua lại nếu không có yêu cầu riêng vì đổi
 * là đổi cả giao diện (§0.0).
 */
export function FilterSelect({
  value,
  onChange,
  options,
  labelPrefix,
  icon,
  allLabel,
  placeholder = "Chọn...",
  searchable = false,
  searchPlaceholder = "Tìm kiếm...",
  className = "",
  buttonClassName = "",
  panelClassName = "",
  align = "left",
  ariaLabel,
  disabled = false,
  fullWidth = false,
}: FilterSelectProps) {
  const [coords, setCoords] = useState<FilterSelectCoords | null>(null);
  const [search, setSearch] = useState("");
  const containerRef = useRef<HTMLDivElement>(null);
  const triggerRef = useRef<HTMLButtonElement>(null);
  const panelRef = useRef<HTMLDivElement>(null);
  const open = coords !== null;

  const normalizedOptions = useMemo<FilterSelectItem[]>(() => {
    return options.map((opt) => {
      if (typeof opt === "string") {
        return { value: opt, label: opt };
      }
      return {
        value: opt.value,
        label: opt.label,
        colorDot: opt.colorDot,
        badge: opt.badge,
      };
    });
  }, [options]);

  const filteredOptions = useMemo(() => {
    if (!searchable || !search.trim()) {
      return normalizedOptions;
    }
    const q = search.trim().toLowerCase();
    return normalizedOptions.filter((opt) => opt.label.toLowerCase().includes(q));
  }, [normalizedOptions, searchable, search]);

  const selectedOption = normalizedOptions.find((o) => o.value === value);
  const displayLabel = selectedOption ? selectedOption.label : value || allLabel || placeholder;

  const close = useCallback((returnFocus: boolean) => {
    setCoords(null);
    setSearch("");
    if (returnFocus) {
      triggerRef.current?.focus();
    }
  }, []);

  usePopoverDismiss({ open, anchorRef: containerRef, panelRef, onDismiss: close });

  const handleToggle = () => {
    if (open) {
      close(false);
      return;
    }
    const rect = containerRef.current?.getBoundingClientRect();
    if (!rect) {
      return;
    }
    setCoords(panelCoordsFor(rect, { align, fullWidth }));
  };

  const handleSelect = (nextValue: string) => {
    onChange(nextValue);
    close(true);
  };

  return (
    <div
      ref={containerRef}
      className={`relative ${open ? "z-[70]" : ""} ${fullWidth ? "block w-full" : "inline-block"} text-left ${className}`}
      onClick={(e) => e.stopPropagation()}
    >
      <button
        ref={triggerRef}
        type="button"
        disabled={disabled}
        onClick={handleToggle}
        aria-haspopup="listbox"
        aria-expanded={open}
        aria-label={ariaLabel ?? (labelPrefix ? `${labelPrefix} ${displayLabel}` : displayLabel)}
        className={`flex items-center gap-1.5 rounded-lg border border-zinc-200 bg-white shadow-2xs transition-colors hover:border-zinc-300 focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand disabled:cursor-not-allowed disabled:opacity-50 ${
          fullWidth ? "w-full justify-between px-3 py-2 text-xs" : "inline-flex px-2.5 py-1 text-xs"
        } ${open ? "border-brand ring-1 ring-brand/30" : ""} ${buttonClassName}`}
      >
        <div className="flex items-center gap-1.5 truncate">
          {icon !== undefined ? <span className="shrink-0 text-zinc-400">{icon}</span> : null}
          {labelPrefix ? (
            <span className="shrink-0 font-medium text-zinc-400">{labelPrefix}</span>
          ) : null}
          {selectedOption?.colorDot ? (
            <span className={"h-2 w-2 rounded-full shrink-0 " + selectedOption.colorDot} />
          ) : null}
          <span className={"font-semibold truncate " + (value ? "text-zinc-800" : "text-zinc-600")}>
            {displayLabel}
          </span>
        </div>
        <ChevronDown
          className={
            "h-3.5 w-3.5 shrink-0 text-zinc-400 transition-transform duration-200 ml-auto " +
            (open ? "rotate-180 text-brand" : "")
          }
        />
      </button>

      {coords !== null ? (
        <FilterSelectPanel
          coords={coords}
          value={value}
          items={filteredOptions}
          allLabel={allLabel}
          searchable={searchable}
          searchPlaceholder={searchPlaceholder}
          search={search}
          onSearchChange={setSearch}
          onSelect={handleSelect}
          onDismiss={() => close(true)}
          panelClassName={panelClassName}
          panelRef={panelRef}
        />
      ) : null}
    </div>
  );
}
