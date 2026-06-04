"use client";

import Image from "next/image";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { useState } from "react";
import { useUiStore } from "@/stores/ui-store";
import { NAV_ITEMS, type NavItem, type NavLeaf } from "./nav-items";

/** Sidebar trái: logo + menu. Hỗ trợ link đơn và nhóm có dropdown. Active theo pathname. */
export function Sidebar() {
  const pathname = usePathname();
  const sidebarOpen = useUiStore((s) => s.sidebarOpen);
  const setSidebarOpen = useUiStore((s) => s.setSidebarOpen);

  return (
    <>
      {sidebarOpen ? (
        <button
          type="button"
          aria-label="Đóng menu"
          className="fixed inset-0 z-20 bg-black/30 md:hidden"
          onClick={() => setSidebarOpen(false)}
        />
      ) : null}

      <aside
        className={
          "fixed z-30 flex h-full w-60 flex-col border-r border-zinc-200 bg-white " +
          "transition-transform md:static md:translate-x-0 " +
          (sidebarOpen ? "translate-x-0" : "-translate-x-full")
        }
      >
        <div className="flex h-16 items-center border-b border-zinc-200 px-5">
          <Link href="/dashboard" onClick={() => setSidebarOpen(false)} aria-label="Về trang dashboard">
            <Image src="/logobpg.png" alt="BurgerPrints" width={150} height={30} priority />
          </Link>
        </div>
        <nav className="flex flex-1 flex-col gap-1 overflow-y-auto p-3">
          {NAV_ITEMS.map((item) =>
            item.children ? (
              <NavGroup key={item.label} item={item} pathname={pathname} onNavigate={() => setSidebarOpen(false)} />
            ) : (
              <NavLink
                key={item.label}
                href={item.href ?? "#"}
                label={item.label}
                active={pathname === item.href}
                onNavigate={() => setSidebarOpen(false)}
              />
            ),
          )}
        </nav>
      </aside>
    </>
  );
}

function NavLink({
  href,
  label,
  active,
  onNavigate,
  nested = false,
}: {
  href: string;
  label: string;
  active: boolean;
  onNavigate: () => void;
  nested?: boolean;
}) {
  return (
    <Link
      href={href}
      onClick={onNavigate}
      aria-current={active ? "page" : undefined}
      className={
        "rounded-md px-3 py-2 text-sm font-medium transition-colors " +
        (nested ? "ml-3 " : "") +
        (active ? "bg-brand/10 text-brand" : "text-zinc-700 hover:bg-zinc-100 hover:text-brand-navy")
      }
    >
      {label}
    </Link>
  );
}

function NavGroup({
  item,
  pathname,
  onNavigate,
}: {
  item: NavItem;
  pathname: string;
  onNavigate: () => void;
}) {
  const children = item.children ?? [];
  const containsActive = children.some((c: NavLeaf) => c.href === pathname);
  const [open, setOpen] = useState(containsActive);

  return (
    <div className="flex flex-col">
      {/* Cha: chỉ xổ/thu menu con, KHÔNG điều hướng, KHÔNG tô cam */}
      <button
        type="button"
        aria-expanded={open}
        onClick={() => setOpen((v) => !v)}
        className="flex items-center justify-between rounded-md px-3 py-2 text-sm font-medium text-zinc-700 transition-colors hover:bg-zinc-100 hover:text-brand-navy"
      >
        {item.label}
        <span aria-hidden className={"transition-transform " + (open ? "rotate-90" : "")}>
          ›
        </span>
      </button>
      {open ? (
        <div className="mt-1 flex flex-col gap-1">
          {children.map((child) => (
            <NavLink
              key={child.href}
              href={child.href}
              label={child.label}
              active={pathname === child.href}
              onNavigate={onNavigate}
              nested
            />
          ))}
        </div>
      ) : null}
    </div>
  );
}
