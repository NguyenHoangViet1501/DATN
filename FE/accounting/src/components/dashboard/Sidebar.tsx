"use client";

import Image from "next/image";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { useState } from "react";
import { ChevronRight, PanelLeftOpen } from "lucide-react";
import { useAuthStore } from "@/stores/auth-store";
import { useUiStore } from "@/stores/ui-store";
import { visibleNavItems, type NavItem, type NavLeaf } from "./nav-items";

/** Sidebar trái hỗ trợ 2 chế độ: Mở rộng (w-64) và Thu gọn dạng mini-bar chỉ hiện icon (w-16). Bấm vào bất kỳ đâu trên mini sidebar sẽ tự động mở rộng. */
export function Sidebar() {
  const pathname = usePathname();
  const sidebarOpen = useUiStore((s) => s.sidebarOpen);
  const setSidebarOpen = useUiStore((s) => s.setSidebarOpen);
  // Ẩn các mục người dùng không có quyền vào. Layout dashboard chỉ render sau khi store đã
  // rehydrate nên không có cảnh menu hiện rồi biến mất.
  const user = useAuthStore((s) => s.user);
  const navItems = visibleNavItems(user);

  return (
    <>
      {/* Mobile Backdrop */}
      {sidebarOpen ? (
        <button
          type="button"
          aria-label="Đóng menu"
          className="fixed inset-0 z-20 bg-black/40 backdrop-blur-xs md:hidden transition-opacity"
          onClick={() => setSidebarOpen(false)}
        />
      ) : null}

      <aside
        className={
          "fixed z-30 flex h-full flex-col border-r border-zinc-200/80 bg-white transition-all duration-300 shadow-2xs " +
          (sidebarOpen
            ? "w-64 translate-x-0 md:static md:translate-x-0"
            : "w-16 -translate-x-full md:static md:translate-x-0")
        }
      >
        {/* Top Logo - Khi đang thu gọn, bấm vào Logo sẽ tự động mở rộng Sidebar */}
        <div
          className={
            "flex h-16 items-center border-b border-zinc-200/80 bg-zinc-50/50 transition-all " +
            (sidebarOpen
              ? "justify-between px-5"
              : "justify-center px-2 cursor-pointer hover:bg-zinc-100/80")
          }
          onClick={!sidebarOpen ? () => setSidebarOpen(true) : undefined}
          title={!sidebarOpen ? "Bấm để mở rộng sidebar" : undefined}
        >
          {sidebarOpen ? (
            <Link href="/dashboard" aria-label="Về trang dashboard">
              <Image src="/logobpg.png" alt="BurgerPrints" width={140} height={28} priority />
            </Link>
          ) : (
            <button
              type="button"
              onClick={() => setSidebarOpen(true)}
              aria-label="Mở rộng sidebar"
              className="group flex items-center justify-center"
            >
              <Image
                src="/icon.png"
                alt="BurgerPrints"
                width={32}
                height={32}
                priority
                className="rounded-lg shadow-2xs transition-transform group-hover:scale-105"
              />
            </button>
          )}
        </div>

        {/* Navigation Items */}
        <nav className="flex flex-1 flex-col gap-1.5 overflow-y-auto p-2 sm:p-3">
          {navItems.map((item) =>
            item.children ? (
              <NavGroup
                key={item.label}
                item={item}
                pathname={pathname}
                sidebarOpen={sidebarOpen}
                setSidebarOpen={setSidebarOpen}
              />
            ) : (
              <NavLink
                key={item.label}
                href={item.href ?? "#"}
                label={item.label}
                icon={item.icon}
                active={pathname === item.href}
                sidebarOpen={sidebarOpen}
                setSidebarOpen={setSidebarOpen}
              />
            ),
          )}
        </nav>

        {/* Nút Mở rộng nhanh ở góc dưới khi ở chế độ mini */}
        {!sidebarOpen ? (
          <div className="border-t border-zinc-100 p-2 flex justify-center">
            <button
              type="button"
              onClick={() => setSidebarOpen(true)}
              title="Mở rộng sidebar"
              className="flex h-9 w-9 items-center justify-center rounded-lg text-zinc-500 hover:bg-brand/10 hover:text-brand transition-colors"
            >
              <PanelLeftOpen className="h-5 w-5" />
            </button>
          </div>
        ) : null}
      </aside>
    </>
  );
}

function NavLink({
  href,
  label,
  icon: IconComponent,
  active,
  sidebarOpen,
  setSidebarOpen,
  nested = false,
}: {
  href: string;
  label: string;
  icon?: NavItem["icon"];
  active: boolean;
  sidebarOpen: boolean;
  setSidebarOpen: (open: boolean) => void;
  nested?: boolean;
}) {
  const handleClick = () => {
    if (!sidebarOpen) {
      setSidebarOpen(true);
    }
  };

  return (
    <Link
      href={href}
      onClick={handleClick}
      title={!sidebarOpen ? label : undefined}
      aria-current={active ? "page" : undefined}
      className={
        "group flex items-center gap-2.5 rounded-lg transition-all " +
        (sidebarOpen
          ? nested
            ? "ml-1 px-3 py-1.5 text-sm text-zinc-600 "
            : "px-3 py-2 text-sm font-medium "
          : "justify-center p-2.5 ") +
        (active
          ? "bg-brand/10 text-brand font-semibold shadow-2xs"
          : "text-zinc-700 hover:bg-zinc-100/80 hover:text-brand-navy")
      }
    >
      {IconComponent ? (
        <IconComponent
          className={
            "h-5 w-5 shrink-0 transition-colors " +
            (active ? "text-brand" : "text-zinc-500 group-hover:text-brand-navy")
          }
        />
      ) : null}
      {/* Mục con được xuống dòng (không cắt "…") — nhãn dài như "Lịch sử cập nhật sản phẩm" vẫn
          đọc đủ; mục cấp 1 ngắn nên giữ 1 dòng. */}
      {sidebarOpen ? (
        <span className={nested ? "min-w-0 leading-snug" : "truncate"}>{label}</span>
      ) : null}
    </Link>
  );
}

function NavGroup({
  item,
  pathname,
  sidebarOpen,
  setSidebarOpen,
}: {
  item: NavItem;
  pathname: string;
  sidebarOpen: boolean;
  setSidebarOpen: (open: boolean) => void;
}) {
  const children = item.children ?? [];
  const containsActive = children.some((c: NavLeaf) => c.href === pathname);
  const [open, setOpen] = useState(containsActive);
  const IconComponent = item.icon;

  if (!sidebarOpen) {
    // Mini Icon mode: Render single icon button for group with tooltip & active indicator
    // Bấm vào icon sẽ tự động mở rộng sidebar và mở menu con
    return (
      <div className="relative group/mini flex justify-center">
        <button
          type="button"
          onClick={() => {
            setOpen(true);
            setSidebarOpen(true);
          }}
          title={item.label}
          className={
            "flex h-10 w-10 items-center justify-center rounded-lg transition-all " +
            (containsActive
              ? "bg-brand/10 text-brand font-semibold shadow-2xs"
              : "text-zinc-700 hover:bg-zinc-100/80 hover:text-brand-navy")
          }
        >
          {IconComponent ? (
            <IconComponent
              className={
                "h-5 w-5 shrink-0 transition-colors " +
                (containsActive ? "text-brand" : "text-zinc-500")
              }
            />
          ) : null}
        </button>

        {/* Hover Flyout for Mini Bar Submenu */}
        <div className="absolute left-14 top-0 z-50 hidden min-w-[180px] flex-col rounded-xl border border-zinc-200/80 bg-white p-2 shadow-lg group-hover/mini:flex">
          <div className="px-2 py-1 text-xs font-bold text-brand-navy border-b border-zinc-100 mb-1">
            {item.label}
          </div>
          {children.map((child) => (
            <Link
              key={child.href}
              href={child.href}
              onClick={() => setSidebarOpen(true)}
              className={
                "rounded-md px-2.5 py-1.5 text-xs font-medium transition-colors " +
                (pathname === child.href
                  ? "bg-brand/10 text-brand font-semibold"
                  : "text-zinc-700 hover:bg-zinc-100")
              }
            >
              {child.label}
            </Link>
          ))}
        </div>
      </div>
    );
  }

  return (
    <div className="flex flex-col">
      <button
        type="button"
        aria-expanded={open}
        onClick={() => setOpen((v) => !v)}
        className={
          "group flex items-center justify-between rounded-lg px-3 py-2 text-sm font-medium transition-all " +
          (containsActive
            ? "text-brand font-semibold"
            : "text-zinc-700 hover:bg-zinc-100/80 hover:text-brand-navy")
        }
      >
        <div className="flex items-center gap-2.5">
          {IconComponent ? (
            <IconComponent
              className={
                "h-5 w-5 shrink-0 transition-colors " +
                (containsActive ? "text-brand" : "text-zinc-500 group-hover:text-brand-navy")
              }
            />
          ) : null}
          <span className="truncate">{item.label}</span>
        </div>
        <ChevronRight
          aria-hidden
          className={
            "h-4 w-4 shrink-0 text-zinc-400 transition-transform duration-200 " +
            (open ? "rotate-90 text-brand" : "")
          }
        />
      </button>
      {open ? (
        <div className="mt-1 flex flex-col gap-0.5 border-l-2 border-zinc-100 ml-5 pl-1">
          {children.map((child) => (
            <NavLink
              key={child.href}
              href={child.href}
              label={child.label}
              active={pathname === child.href}
              sidebarOpen={sidebarOpen}
              setSidebarOpen={setSidebarOpen}
              nested
            />
          ))}
        </div>
      ) : null}
    </div>
  );
}
