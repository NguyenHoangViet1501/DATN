"use client";

import Image from "next/image";
import { useRouter } from "next/navigation";
import { useEffect, type ReactNode } from "react";
import { useAuthStore } from "@/stores/auth-store";

/** Layout 2 cột cho đăng nhập/đăng ký: trái banner, phải logo + form. Đã đăng nhập → /dashboard. */
export default function AuthLayout({ children }: { children: ReactNode }) {
  const router = useRouter();
  const user = useAuthStore((s) => s.user);

  useEffect(() => {
    if (user) {
      router.replace("/dashboard");
    }
  }, [user, router]);

  return (
    <div className="flex min-h-screen">
      {/* Banner trái (ẩn trên mobile) */}
      <div className="relative hidden w-1/2 lg:block">
        <Image
          src="/banner.png"
          alt=""
          fill
          priority
          sizes="(min-width: 1024px) 50vw, 0px"
          className="object-cover"
        />
      </div>

      {/* Panel phải: nền xám nhạt #F2F4F7, card trắng nổi bật chứa logo (giữa) + form */}
      <div className="flex w-full items-center justify-center bg-[#F2F4F7] px-6 py-10 lg:w-1/2">
        <div className="w-full max-w-md rounded-2xl bg-white p-8 shadow-sm">
          <div className="mb-8 flex flex-col items-center gap-2">
            <Image src="/logobpg.png" alt="BurgerPrints" width={220} height={44} priority />
            <p className="text-sm text-zinc-500">Accounting price reconciliation tool</p>
          </div>
          {children}
        </div>
      </div>
    </div>
  );
}
