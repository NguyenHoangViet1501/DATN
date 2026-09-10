"use client";

import Link from "next/link";
import { LogOut, PanelLeftClose, PanelLeftOpen, User } from "lucide-react";
import { Button } from "@/components/ui/Button";
import { useLogout } from "@/features/auth/hooks/use-auth";
import { useAuthStore } from "@/stores/auth-store";
import { useUiStore } from "@/stores/ui-store";

/** Header dashboard: nút toggle sidebar (icon) + Welcome user + Pill User click vào /dashboard/accounts + Nút Đăng xuất ở navbar. */
export function DashboardHeader() {
  const user = useAuthStore((s) => s.user);
  // useLogout (không phải store.logout) để refresh token được THU HỒI ở server — xoá mỗi phía
  // client thì token vẫn sống tới 7 ngày, ai copy được nó vẫn đăng nhập lại được.
  const logout = useLogout();
  const sidebarOpen = useUiStore((s) => s.sidebarOpen);
  const toggleSidebar = useUiStore((s) => s.toggleSidebar);

  const name = user?.displayName ?? user?.email ?? "Người dùng";

  function handleLogout() {
    logout.mutate();
  }

  return (
    <header className="flex h-16 shrink-0 items-center justify-between border-b border-zinc-200/80 bg-white px-4 shadow-2xs md:px-6">
      <div className="flex items-center gap-3">
        <button
          type="button"
          aria-label={sidebarOpen ? "Thu gọn menu" : "Mở rộng menu"}
          title={sidebarOpen ? "Thu gọn menu" : "Mở rộng menu"}
          className="flex h-9 w-9 items-center justify-center rounded-lg border border-zinc-200 text-zinc-600 transition-colors hover:bg-zinc-100 hover:text-brand-navy focus:outline-none focus-visible:ring-2 focus-visible:ring-brand/30"
          onClick={toggleSidebar}
        >
          {sidebarOpen ? (
            <PanelLeftClose className="h-5 w-5" />
          ) : (
            <PanelLeftOpen className="h-5 w-5 text-brand" />
          )}
        </button>

        <div className="hidden sm:flex items-center gap-2">
          <h1 className="text-base font-semibold text-brand-navy">
            Xin chào, <span className="text-brand font-bold">{name}</span>
          </h1>
        </div>
      </div>

      <div className="flex items-center gap-3">
        <Link
          href="/dashboard/accounts"
          title="Xem thông tin tài khoản cá nhân"
          className="group flex items-center gap-2 rounded-full border border-zinc-200 bg-zinc-50 px-3 py-1 text-xs text-zinc-700 transition-all hover:border-brand/40 hover:bg-orange-50/60 hover:text-brand"
        >
          <div className="flex h-6 w-6 items-center justify-center rounded-full bg-brand/10 font-bold text-brand transition-colors group-hover:bg-brand group-hover:text-white">
            <User className="h-3.5 w-3.5" />
          </div>
          <span className="max-w-[140px] truncate font-medium sm:max-w-none">{name}</span>
        </Link>

        <Button
          variant="outline"
          size="sm"
          leftIcon={<LogOut className="h-4 w-4 text-red-500" />}
          onClick={handleLogout}
          title="Đăng xuất khỏi hệ thống"
          className="border-red-200 text-red-600 hover:bg-red-50 hover:border-red-300 transition-colors"
        >
          <span className="hidden sm:inline">Đăng xuất</span>
        </Button>
      </div>
    </header>
  );
}
