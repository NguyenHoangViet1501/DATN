"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { Factory, Flame, Package, Truck } from "lucide-react";

const TABS = [
  { href: "/dashboard/products", label: "Danh sách sản phẩm", icon: Package },
  { href: "/dashboard/products/promotion", label: "Sản phẩm khuyến mãi", icon: Flame },
  { href: "/dashboard/products/supplier-price", label: "Bảng giá trả sup", icon: Factory },
  { href: "/dashboard/products/supplier-ship", label: "Giá ship trả sup", icon: Truck },
];

/** Tab con trang quản lý sản phẩm dạng Pill Segmented Control với icons. */
export function ProductTabs() {
  const pathname = usePathname();

  return (
    <div className="inline-flex flex-wrap items-center gap-1 rounded-xl border border-zinc-200/80 bg-zinc-100/80 p-1 shadow-2xs">
      {TABS.map((t) => {
        const active = pathname === t.href;
        const IconComponent = t.icon;
        return (
          <Link
            key={t.href}
            href={t.href}
            className={
              "flex items-center gap-2 rounded-lg px-3.5 py-2 text-xs font-semibold transition-all " +
              (active
                ? "bg-white text-brand shadow-xs"
                : "text-zinc-600 hover:text-zinc-900")
            }
          >
            <IconComponent className={"h-3.5 w-3.5 " + (active ? "text-brand" : "text-zinc-500")} />
            <span>{t.label}</span>
          </Link>
        );
      })}
    </div>
  );
}
