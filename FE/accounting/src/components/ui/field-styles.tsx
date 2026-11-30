import type { ReactNode } from "react";
import { CircleAlert } from "lucide-react";

/** Class ô nhập dùng chung cho TextField / PasswordField (cao 40px, chữ sm, viền đỏ khi lỗi). */
export const FIELD_INPUT_CLASS =
  "h-10 w-full rounded-lg border border-zinc-300 bg-white px-3 text-sm text-zinc-900 shadow-2xs outline-none transition " +
  "placeholder:text-zinc-400 hover:border-zinc-400 " +
  "focus:border-brand focus:ring-1 focus:ring-brand " +
  "aria-[invalid=true]:border-red-400 aria-[invalid=true]:bg-red-50/40 aria-[invalid=true]:focus:ring-red-400";

export const FIELD_LABEL_CLASS = "text-sm font-medium text-zinc-700";

/** Icon đầu ô (đặt tuyệt đối bên trái; input cần thêm pl-9). */
export function FieldIcon({ children }: { children: ReactNode }) {
  return (
    <span className="pointer-events-none absolute inset-y-0 left-3 flex items-center text-zinc-400 [&>svg]:h-4 [&>svg]:w-4">
      {children}
    </span>
  );
}

/** Dòng lỗi dưới ô nhập. */
export function FieldError({ message }: { message: string | undefined }) {
  if (!message) {
    return null;
  }
  return (
    <p className="flex items-center gap-1 text-xs text-red-600">
      <CircleAlert className="h-3.5 w-3.5 shrink-0" />
      {message}
    </p>
  );
}
