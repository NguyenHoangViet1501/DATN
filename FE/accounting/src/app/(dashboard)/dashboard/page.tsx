import { Suspense } from "react";
import { DashboardTabs } from "@/components/dashboard/DashboardTabs";

/**
 * Trang Dashboard — chỉ bố cục (§2.7): 2 tab Doanh thu / Giá vốn & Lợi nhuận, mỗi tab tự giữ state.
 * DashboardTabs đọc `?tab=` bằng useSearchParams nên phải nằm trong Suspense (Next.js yêu cầu khi
 * build production).
 */
export default function DashboardPage() {
  return (
    <Suspense fallback={<div className="h-96 animate-pulse rounded-2xl bg-slate-100/70" />}>
      <DashboardTabs />
    </Suspense>
  );
}
