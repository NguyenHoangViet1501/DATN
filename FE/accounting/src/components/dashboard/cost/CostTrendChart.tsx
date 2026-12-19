"use client";

import {
  Area,
  AreaChart,
  Bar,
  BarChart,
  CartesianGrid,
  Legend,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import type { CostTrendPoint } from "@/features/dashboard/schemas/cost-dashboard-schema";
import { formatAxisUsd, tooltipUsd, trimTrailingEmpty } from "./cost-format";

const TOOLTIP_STYLE = {
  backgroundColor: "#ffffff",
  borderColor: "#cbd5e1",
  borderRadius: "12px",
  boxShadow: "0 10px 15px -3px rgba(0, 0, 0, 0.1)",
  fontSize: "12px",
};

const AXIS_TICK = { fill: "#64748b", fontSize: 12 };

/**
 * Xu hướng theo thời gian, cùng phong cách biểu đồ vùng với dashboard doanh thu.
 * Trên: xưởng tính / tự tính. Dưới: tiền xưởng tính thừa / thiếu — tách biểu đồ riêng vì nhỏ hơn
 * tổng tiền hàng trăm lần, vẽ chung trục sẽ dẹt sát đáy.
 */
export function CostTrendChart({
  data,
  isLoading,
}: {
  data: CostTrendPoint[];
  isLoading: boolean;
}) {
  if (isLoading) {
    return (
      <div className="flex h-full min-h-[420px] w-full animate-pulse items-center justify-center rounded-2xl border border-slate-200 bg-slate-50">
        <span className="text-sm font-medium text-slate-400">Đang tải biểu đồ xu hướng...</span>
      </div>
    );
  }
  const chartData = trimTrailingEmpty(data, (p) => p.workshopTotal === 0 && p.selfTotal === 0);
  return (
    <div className="flex h-full flex-col gap-3 rounded-2xl border border-slate-200/80 bg-white p-5 shadow-sm">
      <div>
        <h2 className="text-base font-bold text-slate-900">Xu hướng Giá vốn & Chênh lệch</h2>
        <p className="text-xs text-slate-500">
          So sánh tiền Xưởng tính trên hoá đơn với số Tự tính theo bảng giá trả sup, và tiền xưởng
          tính thừa / thiếu theo từng mốc thời gian
        </p>
      </div>

      <div className="min-h-[260px] w-full flex-1 pt-2">
        <ResponsiveContainer width="100%" height="100%">
          <AreaChart data={chartData} margin={{ top: 10, right: 10, left: -10, bottom: 0 }}>
            <defs>
              <linearGradient id="costWorkshopFill" x1="0" y1="0" x2="0" y2="1">
                <stop offset="5%" stopColor="#2563eb" stopOpacity={0.4} />
                <stop offset="95%" stopColor="#2563eb" stopOpacity={0} />
              </linearGradient>
              <linearGradient id="costSelfFill" x1="0" y1="0" x2="0" y2="1">
                <stop offset="5%" stopColor="#10b981" stopOpacity={0.3} />
                <stop offset="95%" stopColor="#10b981" stopOpacity={0} />
              </linearGradient>
            </defs>
            <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#e2e8f0" />
            <XAxis dataKey="label" tickLine={false} axisLine={false} tick={AXIS_TICK} />
            <YAxis
              tickLine={false}
              axisLine={false}
              tickFormatter={formatAxisUsd}
              tick={AXIS_TICK}
            />
            <Tooltip formatter={tooltipUsd} contentStyle={TOOLTIP_STYLE} />
            <Legend
              verticalAlign="top"
              align="right"
              height={36}
              iconType="circle"
              wrapperStyle={{ fontSize: "12px" }}
            />
            <Area
              type="monotone"
              dataKey="workshopTotal"
              name="Xưởng tính"
              stroke="#2563eb"
              strokeWidth={2.5}
              fillOpacity={1}
              fill="url(#costWorkshopFill)"
            />
            <Area
              type="monotone"
              dataKey="selfTotal"
              name="Tự tính (bảng giá)"
              stroke="#10b981"
              strokeWidth={2}
              fillOpacity={1}
              fill="url(#costSelfFill)"
            />
          </AreaChart>
        </ResponsiveContainer>
      </div>

      <div className="border-t border-slate-100 pt-3">
        <p className="text-xs font-semibold text-slate-600">Tiền xưởng tính thừa / thiếu</p>
        <div className="h-[130px] w-full">
          <ResponsiveContainer width="100%" height="100%">
            <BarChart
              data={chartData}
              margin={{ top: 8, right: 10, left: -10, bottom: 0 }}
              barGap={2}
            >
              <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#e2e8f0" />
              <XAxis dataKey="label" tickLine={false} axisLine={false} tick={AXIS_TICK} />
              <YAxis
                tickLine={false}
                axisLine={false}
                tickFormatter={formatAxisUsd}
                tick={{ fill: "#94a3b8", fontSize: 11 }}
              />
              <Tooltip
                formatter={tooltipUsd}
                contentStyle={TOOLTIP_STYLE}
                cursor={{ fill: "#f1f5f9" }}
              />
              <Legend
                verticalAlign="top"
                align="right"
                height={24}
                iconType="circle"
                wrapperStyle={{ fontSize: "12px" }}
              />
              <Bar
                dataKey="overcharged"
                name="Xưởng tính thừa"
                fill="#ef4444"
                radius={[4, 4, 0, 0]}
                maxBarSize={18}
              />
              <Bar
                dataKey="undercharged"
                name="Xưởng tính thiếu"
                fill="#f59e0b"
                radius={[4, 4, 0, 0]}
                maxBarSize={18}
              />
            </BarChart>
          </ResponsiveContainer>
        </div>
      </div>
    </div>
  );
}
