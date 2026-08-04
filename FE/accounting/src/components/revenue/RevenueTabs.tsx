"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { FileText, Zap } from "lucide-react";

const TABS = [
  { href: "/dashboard/revenue/import-report", label: "Import report", icon: FileText },
  { href: "/dashboard/revenue/reconcile", label: "Đối soát nhanh", icon: Zap },
];

/** Sub-navigation module Đối soát doanh thu dạng Pill Segmented Control với icons. */
export function RevenueTabs() {
  const pathname = usePathname();

  return (
    <div className="inline-flex flex-wrap items-center gap-1 rounded-xl border border-zinc-200/80 bg-zinc-100/80 p-1 shadow-2xs">
      {TABS.map((t) => {
        const active = pathname.startsWith(t.href);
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
