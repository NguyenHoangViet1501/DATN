"use client";

import { useRouter } from "next/navigation";
import { useEffect, type ReactNode } from "react";
import { Breadcrumb } from "@/components/dashboard/Breadcrumb";
import { DashboardHeader } from "@/components/dashboard/DashboardHeader";
import { Sidebar } from "@/components/dashboard/Sidebar";
import { useAuthStore, useIsSignedIn } from "@/stores/auth-store";

/**
 * Guard client-side: chưa đăng nhập → /login. Render sidebar + header + content.
 *
 * Đây chỉ là guard TRẢI NGHIỆM, không phải guard bảo mật — dữ liệu được bảo vệ ở BE (mọi API đều
 * đòi Bearer token). Bỏ qua guard này cũng chỉ thấy khung trang rỗng vì mọi lời gọi API sẽ 401.
 */
export default function DashboardLayout({ children }: { children: ReactNode }) {
  const router = useRouter();
  // Dùng chung điều kiện với (auth)/layout — xem javadoc của useIsSignedIn.
  const signedIn = useIsSignedIn();
  const hydrated = useAuthStore((s) => s.hydrated);

  useEffect(() => {
    // Chỉ điều hướng sau khi đã rehydrate xong (F5: tránh đẩy về /login khi user chưa kịp đọc từ
    // localStorage → giữ nguyên route đang xem).
    if (hydrated && !signedIn) {
      router.replace("/login");
    }
  }, [hydrated, signedIn, router]);

  if (!hydrated || !signedIn) {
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
