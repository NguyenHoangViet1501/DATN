"use client";

import { useRouter } from "next/navigation";
import { useEffect, type ReactNode } from "react";
import { Breadcrumb } from "@/components/dashboard/Breadcrumb";
import { DashboardHeader } from "@/components/dashboard/DashboardHeader";
import { Sidebar } from "@/components/dashboard/Sidebar";
import { useAuthStore } from "@/stores/auth-store";

/** Guard client-side (chưa JWT): chưa đăng nhập → /login. Render sidebar + header + content. */
export default function DashboardLayout({ children }: { children: ReactNode }) {
  const router = useRouter();
  const user = useAuthStore((s) => s.user);
  const hydrated = useAuthStore((s) => s.hydrated);

  useEffect(() => {
    // Chỉ điều hướng sau khi đã rehydrate xong (F5: tránh đẩy về /login khi user chưa kịp đọc từ
    // localStorage → giữ nguyên route đang xem).
    if (hydrated && !user) {
      router.replace("/login");
    }
  }, [hydrated, user, router]);

  if (!hydrated || !user) {
    return <div className="grid h-screen place-items-center text-zinc-500">Đang tải...</div>;
  }

  return (
    <div className="flex h-screen overflow-hidden bg-zinc-50">
      <Sidebar />
      <div className="flex min-w-0 flex-1 flex-col">
        <DashboardHeader />
        <main className="flex flex-1 flex-col gap-3 overflow-y-auto p-4 md:p-6">
          <Breadcrumb />
          {children}
        </main>
      </div>
    </div>
  );
}
