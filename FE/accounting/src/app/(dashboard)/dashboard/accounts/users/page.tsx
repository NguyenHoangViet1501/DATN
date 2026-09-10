"use client";

import Link from "next/link";
import { UserListPanel } from "@/components/users/UserListPanel";
import { hasRole } from "@/features/auth/schemas/auth-schema";
import { useAuthStore } from "@/stores/auth-store";

/**
 * Danh sách tài khoản — chỉ quản trị viên.
 *
 * Guard ở đây CHỈ để không bày ra màn hình chắc chắn nhận 403; quyền thật do BE quyết định
 * (SecurityConfig chặn toàn bộ /api/v1/users cho ADMIN).
 */
export default function UsersPage() {
  const user = useAuthStore((s) => s.user);
  const hydrated = useAuthStore((s) => s.hydrated);

  if (!hydrated) {
    return null;
  }

  if (!hasRole(user, "ADMIN")) {
    return (
      <div className="flex flex-col items-center gap-3 py-16 text-center">
        <p className="text-zinc-600">
          Chỉ quản trị viên mới xem được danh sách tài khoản.
        </p>
        <Link href="/dashboard" className="font-medium text-brand hover:underline">
          Về trang tổng quan
        </Link>
      </div>
    );
  }

  return (
    <div className="flex flex-col gap-5">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-brand-navy">Danh sách tài khoản</h1>
        <p className="mt-1 text-sm text-zinc-500">
          Xem, tạo, đổi mật khẩu và xoá tài khoản người dùng trong hệ thống.
        </p>
      </div>
      <UserListPanel />
    </div>
  );
}
