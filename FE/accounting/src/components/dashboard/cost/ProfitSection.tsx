"use client";

import {
  Area,
  AreaChart,
  CartesianGrid,
  Legend,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import type { CostProfit } from "@/features/dashboard/schemas/cost-dashboard-schema";
import {
  formatAxisUsd,
  formatCount,
  formatPct,
  formatUsd,
  tooltipUsd,
  trimTrailingEmpty,
} from "./cost-format";
import { ProfitTable } from "./ProfitTable";

/**
 * Lợi nhuận gộp = doanh thu − giá vốn trên các đơn có cả hai (doanh thu lấy từ kỳ doanh thu ĐÃ hoàn
 * thành — cùng số với tab Doanh thu).
 */
export function ProfitSection({
  profit,
  isLoading,
}: {
  profit: CostProfit | undefined;
  isLoading: boolean;
}) {
  if (isLoading || !profit) {
    return <div className="h-[420px] animate-pulse rounded-2xl bg-slate-100/70" />;
  }
  const coverage = profit.revenueOrders === 0 ? 0 : (profit.orders / profit.revenueOrders) * 100;
  return (
    <section className="flex flex-col gap-4 rounded-2xl border border-slate-200/80 bg-white p-5 shadow-sm">
      <div className="flex flex-col gap-1 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <h2 className="text-base font-bold text-slate-900">Lợi nhuận gộp</h2>
          <p className="text-xs text-slate-500">
            Doanh thu (kỳ doanh thu đã hoàn thành) − giá vốn, trên {formatCount(profit.orders)} đơn
            có cả hai · phủ {formatPct(coverage)} số đơn có doanh thu trong kỳ
          </p>
        </div>
      </div>

      <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
        <Metric
          label="Doanh thu tự tính"
          value={formatUsd(profit.revenueSelf)}
          sub={`Thực tế ${formatUsd(profit.revenueActual)}`}
        />
        <Metric
          label="Giá vốn tự tính"
          value={formatUsd(profit.costSelf)}
          sub={`Xưởng tính ${formatUsd(profit.costActual)}`}
        />
        <Metric
          label="Lợi nhuận gộp"
          value={formatUsd(profit.profitSelf)}
          sub={`Thực tế ${formatUsd(profit.profitActual)} (${formatCount(profit.actualOrders)} đơn)`}
          highlight
        />
        <Metric
          label="Biên lợi nhuận"
          value={formatPct(profit.marginSelfPct)}
          sub={`Thực tế ${formatPct(profit.marginActualPct)}`}
          highlight
        />
      </div>

      <div className="h-[260px]">
        <ResponsiveContainer width="100%" height="100%">
          <AreaChart
            data={trimTrailingEmpty(profit.trend, (p) => p.revenue === 0 && p.cost === 0)}
            margin={{ top: 10, right: 10, left: -10, bottom: 0 }}
          >
            <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#e2e8f0" />
            <XAxis
              dataKey="label"
              tickLine={false}
              axisLine={false}
              tick={{ fill: "#64748b", fontSize: 12 }}
            />
            <YAxis
              tickLine={false}
              axisLine={false}
              tickFormatter={formatAxisUsd}
              tick={{ fill: "#64748b", fontSize: 12 }}
            />
            <Tooltip
              formatter={tooltipUsd}
              contentStyle={{ borderRadius: "12px", fontSize: "12px" }}
            />
            <Legend
              verticalAlign="top"
              align="right"
              height={32}
              iconType="circle"
              wrapperStyle={{ fontSize: "12px" }}
            />
            <Area
              type="monotone"
              dataKey="revenue"
              name="Doanh thu"
              stroke="#2563eb"
              fill="#2563eb"
              fillOpacity={0.08}
              strokeWidth={2}
            />
            <Area
              type="monotone"
              dataKey="cost"
              name="Giá vốn"
              stroke="#f59e0b"
              fill="#f59e0b"
              fillOpacity={0.08}
              strokeWidth={2}
            />
            <Area
              type="monotone"
              dataKey="profit"
              name="Lợi nhuận gộp"
              stroke="#10b981"
              fill="#10b981"
              fillOpacity={0.2}
              strokeWidth={2.5}
            />
          </AreaChart>
        </ResponsiveContainer>
      </div>

      <div className="grid grid-cols-1 gap-4 xl:grid-cols-3">
        <ProfitTable title="Seller lãi nhiều nhất" rows={profit.sellers} />
        <ProfitTable title="Seller biên thấp nhất (≥ 10 đơn)" rows={profit.lowMarginSellers} />
        <ProfitTable title="Lợi nhuận theo xưởng" rows={profit.workshops} />
      </div>
    </section>
  );
}

function Metric({
  label,
  value,
  sub,
  highlight = false,
}: {
  label: string;
  value: string;
  sub: string;
  highlight?: boolean;
}) {
  return (
    <div
      className={`rounded-xl border p-3 ${highlight ? "border-emerald-200 bg-emerald-50/60" : "border-slate-100 bg-slate-50/60"}`}
    >
      <div className="text-[11px] font-semibold uppercase tracking-wider text-slate-500">
        {label}
      </div>
      <div
        className={`mt-1 text-lg font-bold ${highlight ? "text-emerald-700" : "text-slate-900"}`}
      >
        {value}
      </div>
      <div className="text-xs text-slate-500">{sub}</div>
    </div>
  );
}
