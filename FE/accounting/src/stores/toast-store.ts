import { create } from "zustand";

/**
 * Handbook §2.8: global client state (toast notification) → Zustand. Toast bắn từ bất kỳ đâu (kể cả
 * trong mutation hook) và sống sót qua điều hướng route vì store ở tầng app. Tự ẩn do <Toaster/> set
 * timer theo từng toast (store giữ thuần data, không chứa side-effect timer).
 */
export type ToastVariant = "success" | "error" | "info";

export interface Toast {
  id: number;
  message: string;
  variant: ToastVariant;
  /** Thời gian hiển thị (ms) trước khi tự ẩn. */
  durationMs: number;
}

const DEFAULT_DURATION_MS = 3000;

interface ToastState {
  toasts: Toast[];
  show: (message: string, variant?: ToastVariant, durationMs?: number) => void;
  dismiss: (id: number) => void;
}

let counter = 0;

export const useToastStore = create<ToastState>((set) => ({
  toasts: [],
  show: (message, variant = "success", durationMs = DEFAULT_DURATION_MS) => {
    counter += 1;
    const toast: Toast = { id: counter, message, variant, durationMs };
    set((state) => ({ toasts: [...state.toasts, toast] }));
  },
  dismiss: (id) => set((state) => ({ toasts: state.toasts.filter((t) => t.id !== id) })),
}));
