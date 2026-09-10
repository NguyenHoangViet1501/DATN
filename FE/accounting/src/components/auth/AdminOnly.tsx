"use client";

import Link from "next/link";
import type { ReactNode } from "react";
import { useAuthStore, useIsAdmin } from "@/stores/auth-store";

/**
 * Chỉ hiện nội dung cho quản trị viên; người khác thấy thông báo thay vì trang trắng hoặc lỗi 403
 * rải rác từ từng lời gọi API.
 *
 * Ẩn mục trong sidebar là chưa đủ — người dùng vẫn gõ thẳng URL được. Đây là lớp thứ hai; lớp thật
 * vẫn là BE (`@PreAuthorize` trên từng endpoint).
 */
export function AdminOnly({ children }: { children: ReactNode }) {
  const hydrated = useAuthStore((s) => s.hydrated);
  const isAdmin = useIsAdmin();

  // Chưa đọc xong localStorage thì chưa biết vai trò — render tạm rỗng để tránh chớp thông báo
  // "không có quyền" rồi lại hiện nội dung.
  if (!hydrated) {
    return null;
  }

  if (!isAdmin) {
    return (
      <div className="flex flex-col items-center gap-3 py-16 text-center">
        <p className="text-zinc-600">Chỉ quản trị viên mới xem được nội dung này.</p>
        <Link href="/dashboard" className="font-medium text-brand hover:underline">
          Về trang tổng quan
        </Link>
      </div>
    );
  }

  return <>{children}</>;
}
