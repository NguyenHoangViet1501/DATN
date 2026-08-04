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
import { type TimeSeriesPoint } from "@/features/dashboard/schemas/dashboard-schema";

interface RevenueTrendChartProps {
  data: TimeSeriesPoint[];
  isLoading?: boolean | undefined;
}

function formatCurrencyTooltip(value: unknown): string {
  if (typeof value === "number") {
    return new Intl.NumberFormat("en-US", {
      style: "currency",
      currency: "USD",
      maximumFractionDigits: 0,
    }).format(value);
  }
  return String(value ?? "$0");
}

function formatYAxis(value: number): string {
  if (value >= 1_000_000) {
    return `$${(value / 1_000_000).toFixed(1)}M`;
  }
  if (value >= 1_000) {
    return `$${(value / 1_000).toFixed(0)}k`;
  }
  return `$${value}`;
}

export function RevenueTrendChart({ data, isLoading = false }: RevenueTrendChartProps) {
  if (isLoading) {
    return (
      <div className="flex h-full min-h-[360px] w-full animate-pulse items-center justify-center rounded-2xl border border-slate-200 bg-slate-50">
        <span className="text-sm font-medium text-slate-400">Đang tải biểu đồ xu hướng...</span>
      </div>
    );
  }

  // Chênh lệch Tier T6-T0 là ĐỘ LỚN ưu đãi, không phải số có hướng: vẽ theo giá trị tuyệt đối để
  // đường không tụt xuống dưới trục 0 (âm thì biểu đồ vùng đọc rất khó). Số có dấu thật vẫn giữ
  // nguyên ở thẻ KPI.
  const chartData = data.map((point) => ({
    ...point,
    tierDiffT6T0: Math.abs(point.tierDiffT6T0),
  }));

  return (
    <div className="flex h-full flex-col justify-between gap-3 rounded-2xl border border-slate-200/80 bg-white p-5 shadow-sm">
      <div className="flex flex-col gap-1 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h2 className="text-base font-bold text-slate-900">
            Xu hướng Doanh thu & Chi phí Đối soát
          </h2>
          <p className="text-xs text-slate-500">
            So sánh Buyer Paid Thực Tế, Tự Tính, Buyer Paid CMS, Doanh Thu (sau Refund) và Chênh lệch
            Tier T6-T0 (vẽ theo độ lớn)
          </p>
        </div>
      </div>

      <div className="flex-1 min-h-[310px] w-full pt-2">
        <ResponsiveContainer width="100%" height="100%">
          <AreaChart data={chartData} margin={{ top: 10, right: 10, left: -10, bottom: 0 }}>
            <defs>
              <linearGradient id="colorBuyerPaidActual" x1="0" y1="0" x2="0" y2="1">
                <stop offset="5%" stopColor="#2563eb" stopOpacity={0.4} />
                <stop offset="95%" stopColor="#2563eb" stopOpacity={0.0} />
              </linearGradient>
              <linearGradient id="colorBuyerPaidSelf" x1="0" y1="0" x2="0" y2="1">
                <stop offset="5%" stopColor="#6366f1" stopOpacity={0.3} />
                <stop offset="95%" stopColor="#6366f1" stopOpacity={0.0} />
              </linearGradient>
            </defs>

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
              tickFormatter={formatYAxis}
              tick={{ fill: "#64748b", fontSize: 12 }}
            />
            <Tooltip
              formatter={formatCurrencyTooltip}
              contentStyle={{
                backgroundColor: "#ffffff",
                borderColor: "#cbd5e1",
                borderRadius: "12px",
                boxShadow: "0 10px 15px -3px rgba(0, 0, 0, 0.1)",
                fontSize: "12px",
              }}
            />
            <Legend
              verticalAlign="top"
              align="right"
              height={36}
              iconType="circle"
              wrapperStyle={{ fontSize: "12px", paddingTop: "0px" }}
            />

            <Area
              type="monotone"
              dataKey="buyerPaidActual"
              name="Buyer Paid Thực Tế"
              stroke="#2563eb"
              strokeWidth={2.5}
              fillOpacity={1}
              fill="url(#colorBuyerPaidActual)"
            />
            <Area
              type="monotone"
              dataKey="buyerPaidSelf"
              name="Buyer Paid Tự Tính"
              stroke="#6366f1"
              strokeWidth={2}
              fillOpacity={1}
              fill="url(#colorBuyerPaidSelf)"
            />
            <Area
              type="monotone"
              dataKey="buyerPaidCms"
              name="Buyer Paid CMS"
              stroke="#10b981"
              strokeWidth={2}
              fillOpacity={0.1}
              fill="#10b981"
            />
            <Area
              type="monotone"
              dataKey="factoryCostNet"
              name="Doanh Thu (sau Refund)"
              stroke="#a855f7"
              strokeWidth={2}
              fillOpacity={0.1}
              fill="#a855f7"
            />
            <Area
              type="monotone"
              dataKey="tierDiffT6T0"
              name="Chênh Lệch Tier T6-T0"
              stroke="#f59e0b"
              strokeWidth={2}
              fillOpacity={0.05}
              fill="#f59e0b"
            />
          </AreaChart>
        </ResponsiveContainer>
      </div>
    </div>
  );
}
