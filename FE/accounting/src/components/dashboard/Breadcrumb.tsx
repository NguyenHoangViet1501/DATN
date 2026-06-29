"use client";

import { usePathname } from "next/navigation";
import { NAV_ITEMS } from "./nav-items";

/** Đường dẫn nhỏ trên nội dung trang, vd: "Quản lý tài khoản › Tài khoản". Suy từ NAV_ITEMS. */
export function Breadcrumb() {
  const pathname = usePathname();
  const trail = buildTrail(pathname);
  if (trail.length === 0) {
    return null;
  }
  return (
    <nav aria-label="Breadcrumb" className="flex items-center gap-2 text-sm text-zinc-500">
      {trail.map((label, i) => (
        <span key={label} className="flex items-center gap-2">
          {i > 0 ? <span aria-hidden>›</span> : null}
          <span className={i === trail.length - 1 ? "font-medium text-zinc-700" : ""}>{label}</span>
        </span>
      ))}
    </nav>
  );
}

function buildTrail(pathname: string): string[] {
  if (pathname === "/dashboard") {
    return ["Dashboard"];
  }
  for (const item of NAV_ITEMS) {
    for (const child of item.children ?? []) {
      // Khớp chính xác hoặc route con sâu hơn (vd .../import-report/{jobId}).
      if (child.href === pathname || pathname.startsWith(child.href + "/")) {
        return [item.label, child.label];
      }
    }
    if (item.href === pathname) {
      return [item.label];
    }
  }
  return [];
}
