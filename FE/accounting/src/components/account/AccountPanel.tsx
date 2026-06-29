"use client";

import { useRouter } from "next/navigation";
import { useAuthStore } from "@/stores/auth-store";

/** Thông tin tài khoản (tên hiển thị, email) + nút Đổi mật khẩu → điều hướng sang trang đổi mật khẩu. */
export function AccountPanel() {
  const router = useRouter();
  const user = useAuthStore((s) => s.user);

  if (!user) {
    return null;
  }

  return (
    <section className="flex max-w-xl flex-col gap-4 rounded-xl border border-zinc-200 bg-white p-6 shadow-sm">
      <h2 className="text-lg font-semibold text-brand-navy">Thông tin tài khoản</h2>
      <dl className="flex flex-col gap-2 text-sm">
        <div className="flex gap-3">
          <dt className="w-32 shrink-0 text-zinc-500">Tên hiển thị</dt>
          <dd className="font-medium text-zinc-900">{user.displayName ?? "—"}</dd>
        </div>
        <div className="flex gap-3">
          <dt className="w-32 shrink-0 text-zinc-500">Email</dt>
          <dd className="font-medium text-zinc-900">{user.email}</dd>
        </div>
      </dl>

      <div>
        <button
          type="button"
          onClick={() => router.push("/dashboard/accounts/change-password")}
          className="rounded-md bg-brand px-4 py-2 text-sm font-medium text-white transition-colors hover:bg-brand-dark"
        >
          Đổi mật khẩu
        </button>
      </div>
    </section>
  );
}
