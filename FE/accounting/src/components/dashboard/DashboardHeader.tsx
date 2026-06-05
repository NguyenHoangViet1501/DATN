"use client";

import { useRouter } from "next/navigation";
import { useUiStore } from "@/stores/ui-store";
import { useAuthStore } from "@/stores/auth-store";

/** Header dashboard: nút menu (mobile) + "Welcome, <user>" + Logout. */
export function DashboardHeader() {
  const router = useRouter();
  const user = useAuthStore((s) => s.user);
  const logout = useAuthStore((s) => s.logout);
  const toggleSidebar = useUiStore((s) => s.toggleSidebar);

  const name = user?.displayName ?? user?.email ?? "";

  function handleLogout() {
    logout();
    router.replace("/login");
  }

  return (
    <header className="flex h-16 items-center justify-between border-b border-zinc-200 bg-white px-4 md:px-6">
      <div className="flex items-center gap-3">
        <button
          type="button"
          aria-label="Bật/tắt menu"
          title="Bật/tắt menu"
          className="rounded-md p-2 text-zinc-600 hover:bg-zinc-100"
          onClick={toggleSidebar}
        >
          <span aria-hidden className="block h-0.5 w-5 bg-current shadow-[0_6px_0_currentColor,0_-6px_0_currentColor]" />
        </button>
        <h1 className="text-lg font-semibold text-brand-navy">
          Welcome, <span className="text-brand">{name}</span>
        </h1>
      </div>
      <button
        type="button"
        onClick={handleLogout}
        className="rounded-md border border-zinc-300 px-3 py-1.5 text-sm font-medium text-zinc-700 hover:bg-zinc-100"
      >
        Đăng xuất
      </button>
    </header>
  );
}
