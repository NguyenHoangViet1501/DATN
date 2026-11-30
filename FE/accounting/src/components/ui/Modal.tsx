"use client";

import { type ReactNode, useEffect } from "react";
import { X } from "lucide-react";

interface Props {
  open: boolean;
  onClose: () => void;
  title: string;
  description?: string;
  icon?: ReactNode;
  /** Khoá nút đóng + phím Esc (vd đang upload / đang chạy job). */
  closeDisabled?: boolean;
  /** Class max-width của hộp thoại. Mặc định max-w-lg (như các dialog khác). */
  widthClassName?: string;
  children: ReactNode;
}

/** Khung hộp thoại chuẩn: overlay mờ, header có icon + tiêu đề + mô tả, đóng bằng ✕ hoặc Esc. */
export function Modal({
  open,
  onClose,
  title,
  description,
  icon,
  closeDisabled = false,
  widthClassName = "max-w-lg",
  children,
}: Props) {
  useEffect(() => {
    if (!open) {
      return;
    }
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape" && !closeDisabled) {
        onClose();
      }
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [open, closeDisabled, onClose]);

  if (!open) {
    return null;
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
      <div
        role="dialog"
        aria-modal="true"
        aria-label={title}
        className={`flex max-h-[92vh] w-full ${widthClassName} flex-col overflow-hidden rounded-lg bg-white shadow-xl`}
      >
        <div className="flex items-center gap-3 border-b border-zinc-100 px-6 py-4">
          {icon ? (
            <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-md bg-orange-50 text-brand">
              {icon}
            </div>
          ) : null}
          <div className="min-w-0 flex-1">
            <h2 className="text-base font-bold text-brand-navy">{title}</h2>
            {description ? <p className="text-xs text-zinc-500">{description}</p> : null}
          </div>
          <button
            type="button"
            aria-label="Đóng"
            onClick={onClose}
            disabled={closeDisabled}
            className="-mr-1 rounded p-1 text-zinc-400 hover:bg-zinc-100 hover:text-zinc-700 disabled:cursor-not-allowed disabled:opacity-40"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
        <div className="overflow-y-auto px-6 py-4">{children}</div>
      </div>
    </div>
  );
}
