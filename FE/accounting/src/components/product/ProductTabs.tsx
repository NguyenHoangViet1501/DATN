"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";

const TABS = [
  { href: "/dashboard/products", label: "Danh sách sản phẩm" },
  { href: "/dashboard/products/promotion", label: "Sản phẩm khuyến mãi" },
  // Tab "Giá merge" (MERGED) tạm ẩn khỏi FE — page vẫn còn, chỉ bỏ khỏi điều hướng.
  // { href: "/dashboard/products/merged", label: "Giá merge" },
];

/** Tab con trang quản lý sản phẩm: giá xưởng (FACTORY) / khuyến mãi (PROMOTION). */
export function ProductTabs() {
  const pathname = usePathname();
  return (
    <nav className="flex gap-1 border-b border-zinc-200">
      {TABS.map((t) => {
        const active = pathname === t.href;
        return (
          <Link
            key={t.href}
            href={t.href}
            className={`-mb-px border-b-2 px-3 py-2 text-sm font-medium transition-colors ${
              active
                ? "border-brand text-brand"
                : "border-transparent text-zinc-500 hover:text-zinc-700"
            }`}
          >
            {t.label}
          </Link>
        );
      })}
    </nav>
  );
}
