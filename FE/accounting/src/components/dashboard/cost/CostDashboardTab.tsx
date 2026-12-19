"use client";

import { useState } from "react";
import { DashboardPeriodFilter } from "@/components/dashboard/analytics/DashboardPeriodFilter";
import { useCostAnalytics } from "@/features/dashboard/hooks/use-cost-dashboard";
import { type DashboardPeriodState } from "@/features/dashboard/hooks/use-dashboard-period";
import { CostComponentPanel } from "./CostComponentPanel";
import { CostKpiCards } from "./CostKpiCards";
import { CostInvoiceTable, CostWorkshopTable } from "./CostRankingTables";
import { CostTrendChart } from "./CostTrendChart";
import { ProfitSection } from "./ProfitSection";

/**
 * Tab "Giá vốn" của Dashboard: mình có trả thừa cho xưởng không, xưởng nào, sai ở khoản nào, đòi lại
 * được bao nhiêu — và lợi nhuận gộp (doanh thu − giá vốn). Chỉ tính kỳ đã hoàn thành; chưa có kỳ nào thì
 * mọi số bằng 0 (giống tab Doanh thu, không hiện thông báo riêng). Kỳ / khoảng ngày dùng chung với tab Doanh thu (nhận từ `DashboardTabs`); lọc seller / xưởng là của riêng tab.
 */
export function CostDashboardTab({ periodState }: { periodState: DashboardPeriodState }) {
  const { period, isCustom, customFrom, customTo, from, to } = periodState;
  const [sellerId, setSellerId] = useState("");
  const [workshop, setWorkshop] = useState("");

  const query = useCostAnalytics({
    period,
    from,
    to,
    sellerId: sellerId || undefined,
    workshop: workshop || undefined,
  });
  const data = query.data;
  const displayFrom = isCustom ? customFrom : (data?.startDate ?? "");
  const displayTo = isCustom ? customTo : (data?.endDate ?? "");
  // Lần tải đầu mới hiện khung xương; đổi lọc thì giữ số cũ (placeholderData) cho khỏi nhấp nháy.
  const isLoading = query.isLoading;

  return (
    <div className="flex flex-col gap-6 pb-8">
      <DashboardPeriodFilter
        title="Tổng quan Giá vốn & Lợi nhuận gộp"
        subtitle="Đối chiếu hoá đơn xưởng với bảng giá trả sup: tiền tính thừa / thiếu, xưởng và hoá đơn cần khiếu nại"
        period={period}
        from={displayFrom}
        to={displayTo}
        sellerId={sellerId}
        factoryPartner={workshop}
        options={
          data
            ? {
                sellers: data.options.sellers.map((s) => ({ sellerId: s, sellerEmail: "" })),
                factoryPartners: data.options.workshops,
              }
            : undefined
        }
        isLoadingOptions={isLoading}
        onPeriodChange={periodState.changePeriod}
        onFromChange={(d) => periodState.pickFrom(d, displayTo)}
        onToChange={(d) => periodState.pickTo(d, displayFrom)}
        onSellerChange={setSellerId}
        onFactoryChange={setWorkshop}
        onResetFilters={() => {
          periodState.reset();
          setSellerId("");
          setWorkshop("");
        }}
        onRefresh={() => void query.refetch()}
        isFetching={query.isFetching}
      />

      {query.isError ? (
        <div className="flex items-center justify-between rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được số liệu giá vốn. Vui lòng thử lại.</span>
          <button
            type="button"
            onClick={() => void query.refetch()}
            className="rounded-lg bg-red-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-red-700"
          >
            Thử lại
          </button>
        </div>
      ) : null}

      <CostKpiCards kpi={data?.kpi} isLoading={isLoading} />

      <div className="grid grid-cols-1 items-stretch gap-6 lg:grid-cols-3">
        <div className="lg:col-span-2">
          <CostTrendChart data={data?.trend ?? []} isLoading={isLoading} />
        </div>
        <CostComponentPanel
          components={data?.components ?? []}
          kpi={data?.kpi}
          isLoading={isLoading}
        />
      </div>

      <div className="grid grid-cols-1 gap-6 xl:grid-cols-2">
        <CostWorkshopTable rows={data?.workshops ?? []} />
        <CostInvoiceTable rows={data?.invoices ?? []} />
      </div>

      <ProfitSection profit={data?.profit} isLoading={isLoading} />
    </div>
  );
}
