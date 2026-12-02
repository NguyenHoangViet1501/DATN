import { CircleCheck, Loader2 } from "lucide-react";
import type { EmailAvailability } from "@/features/users/hooks/use-email-availability";

/**
 * Dòng trạng thái dưới ô email: đang kiểm tra / dùng được. Trường hợp trùng hiển thị bằng lỗi đỏ
 * của chính ô nhập (FieldError) nên không lặp ở đây.
 */
export function EmailAvailabilityHint({ status }: { status: EmailAvailability }) {
  if (status === "checking") {
    return (
      <p className="flex items-center gap-1 text-xs text-zinc-500" aria-live="polite">
        <Loader2 className="h-3.5 w-3.5 shrink-0 animate-spin" />
        Đang kiểm tra email…
      </p>
    );
  }
  if (status === "available") {
    return (
      <p className="flex items-center gap-1 text-xs text-emerald-600" aria-live="polite">
        <CircleCheck className="h-3.5 w-3.5 shrink-0" />
        Email chưa có tài khoản — dùng được. Thông tin đăng nhập sẽ gửi tới email này.
      </p>
    );
  }
  return null;
}
