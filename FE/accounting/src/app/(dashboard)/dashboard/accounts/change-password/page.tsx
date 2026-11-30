import { KeyRound } from "lucide-react";
import { ChangePasswordForm } from "@/components/account/ChangePasswordForm";

export default function ChangePasswordPage() {
  return (
    <div className="flex flex-col gap-5">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-brand-navy">Đổi mật khẩu</h1>
        <p className="mt-1 text-sm text-zinc-500">
          Đổi mật khẩu đăng nhập của chính bạn. Mật khẩu mới áp dụng từ lần đăng nhập tiếp theo.
        </p>
      </div>

      <div className="w-full max-w-xl overflow-hidden rounded-xl border border-zinc-200/80 bg-white shadow-2xs">
        <div className="flex items-center gap-3 border-b border-zinc-100 px-6 py-4">
          <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-orange-50 text-brand">
            <KeyRound className="h-4 w-4" />
          </div>
          <div>
            <h2 className="text-sm font-semibold text-brand-navy">Mật khẩu đăng nhập</h2>
            <p className="text-xs text-zinc-500">
              Cần nhập đúng mật khẩu hiện tại để xác nhận đây là bạn.
            </p>
          </div>
        </div>
        <div className="px-6 py-5">
          <ChangePasswordForm />
        </div>
      </div>
    </div>
  );
}
