"use client";

import { usePathname, useSearchParams } from "next/navigation";
import { CircleDollarSign, Factory } from "lucide-react";
import { useDashboardPeriod } from "@/features/dashboard/hooks/use-dashboard-period";
import { CostDashboardTab } from "./cost/CostDashboardTab";
import { RevenueDashboardTab } from "./RevenueDashboardTab";

const TABS = [
  { key: "revenue", label: "Doanh thu", icon: CircleDollarSign },
  { key: "cost", label: "Giá vốn & Lợi nhuận", icon: Factory },
] as const;

type TabKey = (typeof TABS)[number]["key"];

/**
 * Chọn tab Dashboard. Tab đang chọn nằm ở URL (`?tab=cost`) để F5 / gửi link vẫn đúng tab (§2.7);
 * tab không được chọn không render nên state của nó không tồn tại — riêng kỳ / khoảng ngày giữ ở
 * đây để dùng chung: lọc ngày ở tab này, chuyển tab vẫn xem đúng khoảng ngày đó.
 */
export function DashboardTabs() {
  const params = useSearchParams();
  const pathname = usePathname();
  const active: TabKey = params.get("tab") === "cost" ? "cost" : "revenue";
  const periodState = useDashboardPeriod();

  const select = (key: TabKey) => {
    // Đổi query trên CÙNG trang: dùng History API (Next đồng bộ với useSearchParams, không tải lại
    // trang) — router.replace sang chính trang này bị bỏ qua.
    const next = new URLSearchParams(params.toString());
    next.set("tab", key);
    window.history.replaceState(null, "", `${pathname}?${next.toString()}`);
  };

  return (
    <div className="flex flex-col gap-4">
      <div
        role="tablist"
        className="inline-flex self-start rounded-xl border border-slate-200 bg-slate-100/70 p-1"
      >
        {TABS.map(({ key, label, icon: Icon }) => (
          <button
            key={key}
            type="button"
            role="tab"
            aria-selected={active === key}
            onClick={() => select(key)}
            className={`flex items-center gap-2 rounded-lg px-4 py-2 text-sm font-semibold transition-all ${
              active === key
                ? "bg-white text-brand shadow-xs"
                : "text-slate-600 hover:text-slate-900"
            }`}
          >
            <Icon className="h-4 w-4" />
            {label}
          </button>
        ))}
      </div>
      {active === "cost" ? (
        <CostDashboardTab periodState={periodState} />
      ) : (
        <RevenueDashboardTab periodState={periodState} />
      )}
    </div>
  );
}
