"use client";

import { useRouter } from "next/navigation";
import { Key, Mail, ShieldCheck, UserCheck } from "lucide-react";
import { Badge } from "@/components/ui/Badge";
import { Button } from "@/components/ui/Button";
import { useAuthStore } from "@/stores/auth-store";

export function AccountPanel() {
  const router = useRouter();
  const user = useAuthStore((s) => s.user);

  if (!user) {
    return null;
  }

  const getInitials = (name?: string, email?: string): string => {
    if (name && name.trim()) {
      const parts = name.trim().split(" ");
      if (parts.length >= 2) {
        return `${parts[0]?.[0] ?? ""}${parts[parts.length - 1]?.[0] ?? ""}`.toUpperCase();
      }
      return name.slice(0, 2).toUpperCase();
    }
    return (email ?? "US").slice(0, 2).toUpperCase();
  };

  const initials = getInitials(user.displayName ?? undefined, user.email);

  return (
    <div className="flex flex-col gap-6 max-w-3xl">
      {/* Profile Header Card */}
      <div className="flex flex-col gap-5 rounded-2xl border border-zinc-200/80 bg-white p-6 shadow-xs sm:flex-row sm:items-center sm:justify-between">
        <div className="flex items-center gap-4">
          <div className="flex h-16 w-16 shrink-0 items-center justify-center rounded-2xl bg-gradient-to-br from-brand to-brand-dark font-bold text-white text-xl shadow-md ring-4 ring-orange-50">
            {initials}
          </div>
          <div className="flex flex-col gap-1">
            <div className="flex items-center gap-2">
              <h2 className="text-xl font-bold text-brand-navy">
                {user.displayName ?? "Người dùng"}
              </h2>
              <Badge variant="success" icon={<ShieldCheck className="h-3 w-3" />}>
                Đã xác thực
              </Badge>
            </div>
            <p className="text-sm text-zinc-500 flex items-center gap-1.5">
              <Mail className="h-3.5 w-3.5 text-zinc-400" />
              {user.email}
            </p>
          </div>
        </div>

        <div className="shrink-0">
          <Button
            variant="primary"
            leftIcon={<Key className="h-4 w-4" />}
            onClick={() => router.push("/dashboard/accounts/change-password")}
          >
            Đổi mật khẩu
          </Button>
        </div>
      </div>

      {/* Account Details & Security Grid */}
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
        <div className="flex flex-col gap-4 rounded-xl border border-zinc-200/80 bg-white p-5 shadow-2xs">
          <div className="flex items-center gap-2 border-b border-zinc-100 pb-3">
            <UserCheck className="h-4 w-4 text-brand" />
            <h3 className="font-semibold text-zinc-900 text-sm">Thông tin cá nhân</h3>
          </div>
          <dl className="flex flex-col gap-3 text-sm">
            <div className="flex flex-col sm:flex-row sm:justify-between sm:gap-4">
              <dt className="text-zinc-500">Tên hiển thị</dt>
              <dd className="font-medium text-zinc-800">{user.displayName ?? "—"}</dd>
            </div>
            <div className="flex flex-col sm:flex-row sm:justify-between sm:gap-4">
              <dt className="text-zinc-500">Địa chỉ Email</dt>
              <dd className="font-medium text-zinc-800 font-mono text-xs">{user.email}</dd>
            </div>
          </dl>
        </div>

        <div className="flex flex-col gap-4 rounded-xl border border-zinc-200/80 bg-white p-5 shadow-2xs">
          <div className="flex items-center gap-2 border-b border-zinc-100 pb-3">
            <ShieldCheck className="h-4 w-4 text-emerald-600" />
            <h3 className="font-semibold text-zinc-900 text-sm">Bảo mật & Quyền hạn</h3>
          </div>
          <dl className="flex flex-col gap-3 text-sm">
            <div className="flex flex-col sm:flex-row sm:justify-between sm:gap-4">
              <dt className="text-zinc-500">Trạng thái hệ thống</dt>
              <dd>
                <Badge variant="success">Hoạt động bình thường</Badge>
              </dd>
            </div>
            <div className="flex flex-col sm:flex-row sm:justify-between sm:gap-4">
              <dt className="text-zinc-500">Phương thức đăng nhập</dt>
              <dd className="font-medium text-zinc-800">Email & Mật khẩu</dd>
            </div>
          </dl>
        </div>
      </div>
    </div>
  );
}
