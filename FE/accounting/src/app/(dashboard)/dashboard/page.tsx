"use client";

import { useState } from "react";
import { DashboardPeriodFilter } from "@/components/dashboard/analytics/DashboardPeriodFilter";
import { KpiMetricCards } from "@/components/dashboard/analytics/KpiMetricCards";
import { ReconciliationStatusChart } from "@/components/dashboard/analytics/ReconciliationStatusChart";
import { RevenueTrendChart } from "@/components/dashboard/analytics/RevenueTrendChart";
import { TopPerformanceTables } from "@/components/dashboard/analytics/TopPerformanceTables";
import {
  useDashboardAnalytics,
  useDashboardFilterOptions,
} from "@/features/dashboard/hooks/use-dashboard-analytics";
import { type PeriodType } from "@/features/dashboard/schemas/dashboard-schema";

export default function DashboardPage() {
  const [period, setPeriod] = useState<PeriodType>("month");
  // Ngày người dùng TỰ nhập (chỉ dùng ở kỳ "custom"). Kỳ nhanh thì lấy khoảng ngày BE đã áp dụng.
  const [customFrom, setCustomFrom] = useState<string>("");
  const [customTo, setCustomTo] = useState<string>("");
  const [sellerId, setSellerId] = useState<string>("");
  const [factoryPartner, setFactoryPartner] = useState<string>("");

  const isCustom = period === "custom";

  // CHỈ gửi from/to khi người dùng tự chọn ngày. Kỳ nhanh để BE tự suy khoảng — gửi kèm ngày sẽ làm
  // BE hiểu là kỳ tuỳ chọn và đổi cách chia mốc biểu đồ (tháng: 4 tuần → 31 ngày).
  const analytics = useDashboardAnalytics({
    period,
    from: isCustom ? customFrom || undefined : undefined,
    to: isCustom ? customTo || undefined : undefined,
    sellerId: sellerId || undefined,
    factoryPartner: factoryPartner || undefined,
  });

  // Dropdown chỉ đổi theo khoảng thời gian — không truyền sellerId/factoryPartner để danh sách
  // không tự thu về đúng giá trị vừa chọn.
  const filterOptions = useDashboardFilterOptions({
    period,
    from: isCustom ? customFrom || undefined : undefined,
    to: isCustom ? customTo || undefined : undefined,
  });

  const data = analytics.data;

  // Ô ngày hiển thị ĐÚNG khoảng BE đã lọc (`start_date`/`end_date` trong payload) thay vì FE tự tính
  // lại theo "hôm nay" — vừa khỏi lệch múi giờ / hydration với bản prerender tĩnh, vừa đảm bảo ngày
  // trên giao diện luôn khớp dữ liệu đang xem.
  const displayFrom = isCustom ? customFrom : (data?.startDate ?? "");
  const displayTo = isCustom ? customTo : (data?.endDate ?? "");

  const handlePeriodChange = (newPeriod: PeriodType) => {
    setPeriod(newPeriod);
    if (newPeriod !== "custom") {
      setCustomFrom("");
      setCustomTo("");
    }
  };

  // Sửa tay 1 ô ngày → chuyển sang kỳ tuỳ chọn; ô còn lại giữ đúng giá trị đang hiển thị để khoảng
  // ngày không bị hụt một đầu.
  const handleFromChange = (date: string) => {
    setCustomFrom(date);
    setCustomTo((current) => current || displayTo);
    setPeriod("custom");
  };

  const handleToChange = (date: string) => {
    setCustomTo(date);
    setCustomFrom((current) => current || displayFrom);
    setPeriod("custom");
  };

  const handleResetFilters = () => {
    setPeriod("month");
    setCustomFrom("");
    setCustomTo("");
    setSellerId("");
    setFactoryPartner("");
  };

  return (
    <div className="flex flex-col gap-6 pb-8">
      {/* 1. Header Filter Controls Bar */}
      <DashboardPeriodFilter
        period={period}
        from={displayFrom}
        to={displayTo}
        sellerId={sellerId}
        factoryPartner={factoryPartner}
        options={filterOptions.data}
        isLoadingOptions={filterOptions.isLoading}
        onPeriodChange={handlePeriodChange}
        onFromChange={handleFromChange}
        onToChange={handleToChange}
        onSellerChange={setSellerId}
        onFactoryChange={setFactoryPartner}
        onResetFilters={handleResetFilters}
        onRefresh={() => {
          void analytics.refetch();
          void filterOptions.refetch();
        }}
        isFetching={analytics.isFetching}
      />

      {/* Error Banner if any */}
      {analytics.isError ? (
        <div className="flex items-center justify-between rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          <span>Không thể tải dữ liệu Dashboard Analytics. Vui lòng thử lại.</span>
          <button
            type="button"
            onClick={() => void analytics.refetch()}
            className="rounded-lg bg-red-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-red-700 transition-colors"
          >
            Thử lại
          </button>
        </div>
      ) : null}

      {/* 2. Key Performance Metric Cards (6 KPI Cards) */}
      <KpiMetricCards kpi={data?.kpi} isLoading={analytics.isLoading} />

      {/* 3. Main Analytics Charts Layout */}
      {/* Grid Row 1: Revenue Trend (2/3) + Reconciliation Status Donut (1/3) - Perfectly Balanced Height */}
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-3 items-stretch">
        <div className="lg:col-span-2 flex flex-col h-full">
          <RevenueTrendChart
            data={data?.timeSeries ?? []}
            isLoading={analytics.isLoading}
          />
        </div>
        <div className="lg:col-span-1 flex flex-col h-full">
          <ReconciliationStatusChart
            breakdown={data?.reconciliationStatus}
            isLoading={analytics.isLoading}
          />
        </div>
      </div>

      {/* 4. Top Performance Leaderboards & Summary Tables */}
      <TopPerformanceTables
        topSellers={data?.topSellers ?? []}
        factories={data?.factories ?? []}
        isLoading={analytics.isLoading}
      />
    </div>
  );
}
