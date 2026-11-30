"use client";

import { type KeyboardEvent, type ReactNode, useEffect, useId, useRef, useState } from "react";
import { createPortal } from "react-dom";
import { Check, ChevronDown } from "lucide-react";
import { usePopoverPosition } from "@/components/ui/use-popover-position";

export interface SelectOption<T extends string> {
  value: T;
  label: string;
  /** Dòng mô tả phụ dưới nhãn (chỉ hiện trong danh sách). */
  hint?: string;
}

/**
 * md: bộ lọc / ô chọn thường (36px) · form: cùng cỡ TextField/PasswordField (40px) · sm: bộ lọc nhỏ
 * trong bảng · bare: không viền (lồng trong ô khác).
 */
type SelectVariant = "md" | "form" | "sm" | "bare";

const TRIGGER_CLASS: Record<SelectVariant, string> = {
  md: "h-9 rounded-lg border border-zinc-300 bg-white px-3 text-sm shadow-2xs hover:border-zinc-400 focus-visible:border-brand focus-visible:ring-1 focus-visible:ring-brand",
  form: "h-10 rounded-lg border border-zinc-300 bg-white px-3 text-sm shadow-2xs hover:border-zinc-400 focus-visible:border-brand focus-visible:ring-1 focus-visible:ring-brand",
  sm: "rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-xs shadow-2xs hover:border-zinc-300 focus-visible:border-brand",
  bare: "rounded px-1 py-2 text-sm hover:bg-zinc-100 focus-visible:bg-zinc-100",
};

interface Props<T extends string> {
  value: T;
  onChange: (value: T) => void;
  options: readonly SelectOption<T>[];
  ariaLabel?: string;
  id?: string;
  placeholder?: string;
  variant?: SelectVariant;
  disabled?: boolean;
  leftIcon?: ReactNode;
  /** Class cho khung ngoài (thường là độ rộng: w-full, w-56...). */
  className?: string;
}

/**
 * Dropdown chọn 1 giá trị thay cho `<select>` gốc (danh sách gốc do trình duyệt vẽ, không style
 * được). Danh sách render qua portal (không bị dialog có overflow cắt), tự lật lên khi thiếu chỗ.
 * Bàn phím: ↑/↓ di chuyển, Enter/Space chọn, Esc/Tab đóng, Home/End về đầu/cuối.
 */
export function Select<T extends string>({
  value,
  onChange,
  options,
  ariaLabel,
  id,
  placeholder = "— Chọn —",
  variant = "md",
  disabled = false,
  leftIcon,
  className = "",
}: Props<T>) {
  const [open, setOpen] = useState(false);
  const [activeIndex, setActiveIndex] = useState(0);
  const triggerRef = useRef<HTMLButtonElement>(null);
  const listRef = useRef<HTMLDivElement>(null);
  const listId = useId();
  const position = usePopoverPosition(triggerRef, open);
  const selectedIndex = options.findIndex((o) => o.value === value);
  const selected = selectedIndex >= 0 ? options[selectedIndex] : undefined;

  // Bấm ra ngoài (không phải nút mở / danh sách) → đóng.
  useEffect(() => {
    if (!open) {
      return;
    }
    const onDown = (e: MouseEvent) => {
      const target = e.target as Node;
      if (!triggerRef.current?.contains(target) && !listRef.current?.contains(target)) {
        setOpen(false);
      }
    };
    document.addEventListener("mousedown", onDown);
    return () => document.removeEventListener("mousedown", onDown);
  }, [open]);

  // Mục đang trỏ luôn nằm trong vùng nhìn thấy của danh sách.
  useEffect(() => {
    if (open) {
      document.getElementById(`${listId}-${activeIndex}`)?.scrollIntoView({ block: "nearest" });
    }
  }, [open, activeIndex, listId]);

  const openList = () => {
    setActiveIndex(Math.max(selectedIndex, 0));
    setOpen(true);
  };
  const choose = (index: number) => {
    const option = options[index];
    if (option) {
      onChange(option.value);
    }
    setOpen(false);
    triggerRef.current?.focus();
  };

  const handleKeyDown = (e: KeyboardEvent<HTMLButtonElement>) => {
    if (!open) {
      if (["ArrowDown", "ArrowUp", "Enter", " "].includes(e.key)) {
        e.preventDefault();
        openList();
      }
      return;
    }
    const last = options.length - 1;
    const moves: Record<string, number> = {
      ArrowDown: Math.min(activeIndex + 1, last),
      ArrowUp: Math.max(activeIndex - 1, 0),
      Home: 0,
      End: last,
    };
    if (e.key in moves) {
      e.preventDefault();
      setActiveIndex(moves[e.key] ?? activeIndex);
    } else if (e.key === "Enter" || e.key === " ") {
      e.preventDefault();
      choose(activeIndex);
    } else if (e.key === "Escape") {
      // Chặn Esc lan lên Modal (Esc lúc đang mở danh sách chỉ đóng danh sách).
      e.preventDefault();
      e.stopPropagation();
      setOpen(false);
    } else if (e.key === "Tab") {
      setOpen(false);
    }
  };

  return (
    <div className={"relative " + className}>
      <button
        ref={triggerRef}
        id={id}
        type="button"
        // Mẫu "select-only combobox" (WAI-ARIA 1.2): focus nằm ở nút, mục đang trỏ báo qua activedescendant.
        role="combobox"
        disabled={disabled}
        aria-haspopup="listbox"
        aria-expanded={open}
        aria-controls={open ? listId : undefined}
        aria-activedescendant={open ? `${listId}-${activeIndex}` : undefined}
        {...(ariaLabel ? { "aria-label": ariaLabel } : {})}
        onClick={() => (open ? setOpen(false) : openList())}
        onKeyDown={handleKeyDown}
        className={
          "flex w-full cursor-pointer items-center gap-2 text-left text-zinc-800 transition focus:outline-none disabled:cursor-not-allowed disabled:opacity-50 " +
          TRIGGER_CLASS[variant] +
          (open && variant !== "bare" ? " border-brand ring-1 ring-brand" : "")
        }
      >
        {leftIcon ? <span className="shrink-0 text-zinc-400">{leftIcon}</span> : null}
        <span className={"min-w-0 flex-1 truncate " + (selected ? "" : "text-zinc-400")}>
          {selected?.label ?? placeholder}
        </span>
        {variant === "bare" ? null : (
          <ChevronDown
            className={"h-4 w-4 shrink-0 text-zinc-400 transition " + (open ? "rotate-180" : "")}
          />
        )}
      </button>
      {open && position
        ? createPortal(
            <div
              ref={listRef}
              id={listId}
              role="listbox"
              style={position}
              className="fixed z-[70] max-h-64 overflow-auto rounded-lg border border-zinc-200 bg-white py-1 shadow-lg"
            >
              {options.map((o, i) => {
                const isSelected = o.value === value;
                return (
                  <div
                    key={o.value}
                    id={`${listId}-${i}`}
                    role="option"
                    aria-selected={isSelected}
                    onMouseEnter={() => setActiveIndex(i)}
                    onMouseDown={(e) => e.preventDefault()}
                    onClick={() => choose(i)}
                    className={
                      "flex cursor-pointer items-start gap-2 px-3 py-2 text-sm " +
                      (i === activeIndex ? "bg-zinc-100 " : "") +
                      (isSelected ? "font-medium text-brand" : "text-zinc-700")
                    }
                  >
                    <span className="min-w-0 flex-1">
                      <span className="block truncate">{o.label}</span>
                      {o.hint ? (
                        <span className="block text-xs font-normal text-zinc-500">{o.hint}</span>
                      ) : null}
                    </span>
                    {isSelected ? <Check className="mt-0.5 h-4 w-4 shrink-0" /> : null}
                  </div>
                );
              })}
            </div>,
            document.body,
          )
        : null}
    </div>
  );
}
