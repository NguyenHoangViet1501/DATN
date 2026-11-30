"use client";

import { ChevronDown, Loader2 } from "lucide-react";
import { useEffect, useRef, useState, type ReactNode } from "react";
import {
  BUTTON_BASE_STYLES,
  BUTTON_SIZE_STYLES,
  BUTTON_VARIANT_STYLES,
  type ButtonSize,
  type ButtonVariant,
} from "./Button";

export interface DropdownButtonItem {
  key: string;
  label: string;
  icon?: ReactNode;
  description?: string;
  onClick: () => void;
  disabled?: boolean;
  danger?: boolean;
  title?: string;
}

export interface DropdownButtonProps {
  label: string;
  items: readonly DropdownButtonItem[];
  variant?: ButtonVariant;
  size?: ButtonSize;
  leftIcon?: ReactNode;
  loading?: boolean;
  disabled?: boolean;
  align?: "left" | "right";
  className?: string;
  ariaLabel?: string;
}

/**
 * Nút dropdown hành động gom nhóm: bấm mở panel menu → chọn 1 tác vụ → tự đóng.
 * Hỗ trợ A11y đầy đủ (phím Escape, đóng khi click ngoài, trả focus về trigger).
 */
export function DropdownButton({
  label,
  items,
  variant = "outline",
  size = "sm",
  leftIcon,
  loading = false,
  disabled = false,
  align = "right",
  className = "",
  ariaLabel,
}: DropdownButtonProps) {
  const [open, setOpen] = useState(false);
  const containerRef = useRef<HTMLDivElement>(null);
  const triggerRef = useRef<HTMLButtonElement>(null);
  const isDisabled = disabled || loading;

  useEffect(() => {
    if (!open) {
      return;
    }
    const handleDocumentClick = (e: MouseEvent) => {
      const target = e.target;
      if (
        target instanceof Node &&
        containerRef.current &&
        !containerRef.current.contains(target)
      ) {
        setOpen(false);
      }
    };
    document.addEventListener("mousedown", handleDocumentClick);
    return () => document.removeEventListener("mousedown", handleDocumentClick);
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
      ref={containerRef}
      className="relative inline-block text-left shrink-0"
      onClick={(e) => e.stopPropagation()}
      onKeyDown={handleKeyDown}
    >
      <button
        ref={triggerRef}
        type="button"
        disabled={isDisabled}
        onClick={() => setOpen((prev) => !prev)}
        aria-haspopup="menu"
        aria-expanded={open}
        aria-label={ariaLabel ?? label}
        className={
          BUTTON_BASE_STYLES +
          BUTTON_VARIANT_STYLES[variant] +
          " " +
          BUTTON_SIZE_STYLES[size] +
          " " +
          className
        }
      >
        {loading ? (
          <Loader2 className="h-3.5 w-3.5 animate-spin shrink-0" />
        ) : leftIcon ? (
          <span className="shrink-0">{leftIcon}</span>
        ) : null}
        <span>{label}</span>
        <ChevronDown
          className={
            "h-3.5 w-3.5 shrink-0 transition-transform duration-200 " +
            (open ? "rotate-180 text-brand" : "text-zinc-400")
          }
        />
      </button>

      {open && (
        <div
          role="menu"
          aria-orientation="vertical"
          className={
            "absolute z-50 mt-1.5 min-w-[13rem] overflow-hidden rounded-xl border border-zinc-200/80 bg-white p-1 shadow-lg ring-1 ring-black/5 focus:outline-none " +
            (align === "right" ? "right-0" : "left-0")
          }
        >
          {items.map((item) => (
            <button
              key={item.key}
              type="button"
              role="menuitem"
              disabled={item.disabled === true}
              {...(item.title !== undefined ? { title: item.title } : {})}
              onClick={() => {
                setOpen(false);
                item.onClick();
              }}
              className={
                "flex w-full items-center gap-2.5 rounded-lg px-3 py-2 text-left text-xs font-medium transition-colors disabled:cursor-not-allowed disabled:opacity-40 " +
                (item.danger === true
                  ? "text-red-600 hover:bg-red-50"
                  : "text-zinc-700 hover:bg-zinc-100 hover:text-zinc-900")
              }
            >
              {item.icon !== undefined ? (
                <span className="shrink-0" aria-hidden="true">
                  {item.icon}
                </span>
              ) : null}
              <div className="flex flex-col">
                <span>{item.label}</span>
                {item.description ? (
                  <span className="text-[11px] font-normal text-zinc-400">{item.description}</span>
                ) : null}
              </div>
            </button>
          ))}
        </div>
      )}
    </div>
  );
}
