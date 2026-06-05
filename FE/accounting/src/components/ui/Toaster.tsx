"use client";

import { useEffect } from "react";
import { useToastStore, type Toast } from "@/stores/toast-store";

const VARIANT_CLASS: Record<Toast["variant"], string> = {
  success: "bg-green-600 text-white",
  error: "bg-red-600 text-white",
  info: "bg-zinc-800 text-white",
};

/** Vùng hiển thị toast — fixed góc trên phải, mount 1 lần ở Providers. */
export function Toaster() {
  const toasts = useToastStore((s) => s.toasts);

  return (
    <div
      className="pointer-events-none fixed top-4 right-4 z-50 flex flex-col gap-2"
      aria-live="polite"
      role="status"
    >
      {toasts.map((toast) => (
        <ToastItem key={toast.id} toast={toast} />
      ))}
    </div>
  );
}

function ToastItem({ toast }: { toast: Toast }) {
  const dismiss = useToastStore((s) => s.dismiss);

  // Tự ẩn sau durationMs; cleanup timer khi unmount/đổi toast.
  useEffect(() => {
    const timer = window.setTimeout(() => dismiss(toast.id), toast.durationMs);
    return () => window.clearTimeout(timer);
  }, [toast.id, toast.durationMs, dismiss]);

  return (
    <div
      className={
        "pointer-events-auto flex items-center gap-2 rounded-md px-4 py-2.5 text-sm font-medium " +
        "shadow-lg transition-opacity duration-200 " +
        VARIANT_CLASS[toast.variant]
      }
    >
      <span>{toast.message}</span>
      <button
        type="button"
        onClick={() => dismiss(toast.id)}
        aria-label="Đóng thông báo"
        className="ml-2 text-white/80 hover:text-white"
      >
        ✕
      </button>
    </div>
  );
}
