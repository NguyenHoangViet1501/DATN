"use client";

import { useState } from "react";
import { Cell, Pie, PieChart, ResponsiveContainer, Tooltip } from "recharts";
import { type ReconciliationBreakdown } from "@/features/dashboard/schemas/dashboard-schema";

interface ReconciliationStatusChartProps {
  breakdown?: ReconciliationBreakdown | undefined;
  isLoading?: boolean | undefined;
}

const STATUS_COLORS = {
  matched: "#10b981", // Emerald
  mismatch: "#f43f5e", // Rose / Red
  missingPrice: "#f59e0b", // Amber / Yellow
  noPayment: "#94a3b8", // Slate / Gray
};

function formatCurrency(amount: number): string {
  return new Intl.NumberFormat("en-US", {
    style: "currency",
    currency: "USD",
    maximumFractionDigits: 0,
  }).format(amount);
}

function formatNumber(num: number): string {
  return new Intl.NumberFormat("vi-VN").format(num);
}

export function ReconciliationStatusChart({
  breakdown,
  isLoading = false,
}: ReconciliationStatusChartProps) {
  const [hoveredIndex, setHoveredIndex] = useState<number | null>(null);

  if (isLoading || !breakdown) {
    return (
      <div className="flex h-full min-h-[360px] w-full animate-pulse items-center justify-center rounded-2xl border border-slate-200 bg-slate-50">
        <span className="text-sm font-medium text-slate-400">Đang tải trạng thái đối soát...</span>
      </div>
    );
  }

  const pieData = [
    {
      name: "Khớp 100%",
      fullName: "Khớp 100% (Matched)",
      value: breakdown.matched.count,
      pct: breakdown.matched.percentage,
      amount: breakdown.matched.amount,
      color: STATUS_COLORS.matched,
    },
    {
      name: "Lệch tiền",
      fullName: "Lệch tiền (Mismatch)",
      value: breakdown.mismatch.count,
      pct: breakdown.mismatch.percentage,
      amount: breakdown.mismatch.amount,
      color: STATUS_COLORS.mismatch,
    },
    {
      name: "Thiếu bảng giá",
      fullName: "Thiếu bảng giá (Missing)",
      value: breakdown.missingPrice.count,
      pct: breakdown.missingPrice.percentage,
      amount: breakdown.missingPrice.amount,
      color: STATUS_COLORS.missingPrice,
    },
    {
      name: "Chưa thanh toán",
      fullName: "Chưa thanh toán (No Payment)",
      value: breakdown.noPayment.count,
      pct: breakdown.noPayment.percentage,
      amount: breakdown.noPayment.amount,
      color: STATUS_COLORS.noPayment,
    },
  ];

  const activeItem = hoveredIndex !== null ? pieData[hoveredIndex] : null;

  return (
    <div className="flex h-full flex-col justify-between gap-4 rounded-2xl border border-slate-200/80 bg-white p-5 shadow-sm">
      <div>
        <h2 className="text-base font-bold text-slate-900">Phân bổ Trạng thái Đối soát Đơn hàng</h2>
        <p className="text-xs text-slate-500">
          Tỷ lệ đơn khớp 100%, đơn lệch tiền, thiếu bảng giá và đơn chưa có thanh toán
        </p>
      </div>

      <div className="flex flex-1 flex-col items-center justify-between gap-6 md:flex-row">
        {/* Pie Chart Donut with Dynamic Interactive Center Badge */}
        <div className="relative flex h-64 w-full items-center justify-center md:w-1/2">
          <ResponsiveContainer width="100%" height="100%">
            <PieChart margin={{ top: 10, right: 10, bottom: 10, left: 10 }}>
              <Pie
                data={pieData}
                cx="50%"
                cy="50%"
                innerRadius={54}
                outerRadius={84}
                paddingAngle={3}
                dataKey="value"
                onMouseEnter={(_, index) => setHoveredIndex(index)}
                onMouseLeave={() => setHoveredIndex(null)}
              >
                {pieData.map((entry, index) => (
                  <Cell
                    key={`pie-cell-${index}`}
                    fill={entry.color}
                    className="transition-all duration-200 cursor-pointer hover:opacity-90"
                    stroke={hoveredIndex === index ? "#ffffff" : "none"}
                    strokeWidth={hoveredIndex === index ? 2 : 0}
                  />
                ))}
              </Pie>
              <Tooltip
                content={({ active, payload }) => {
                  if (active && payload && payload.length > 0 && payload[0]) {
                    const dataItem = payload[0].payload as (typeof pieData)[0];
                    return (
                      <div className="rounded-xl border border-slate-200 bg-white/95 p-2.5 shadow-xl backdrop-blur-md z-50 text-xs">
                        <div className="flex items-center gap-2 font-bold text-slate-900">
                          <span
                            className="h-2.5 w-2.5 rounded-full"
                            style={{ backgroundColor: dataItem.color }}
                          />
                          <span>{dataItem.fullName}</span>
                        </div>
                        <div className="mt-1 text-slate-600">
                          Số lượng:{" "}
                          <strong className="font-semibold text-slate-900">
                            {formatNumber(dataItem.value)} đơn
                          </strong>{" "}
                          ({dataItem.pct}%)
                        </div>
                        <div className="text-slate-500 font-mono text-[11px]">
                          Giá trị:{" "}
                          <strong className="font-semibold text-slate-800">
                            {formatCurrency(dataItem.amount)}
                          </strong>
                        </div>
                      </div>
                    );
                  }
                  return null;
                }}
                wrapperStyle={{ zIndex: 100, pointerEvents: "none" }}
              />
            </PieChart>
          </ResponsiveContainer>

          {/* Interactive Dynamic Center Badge */}
          <div className="pointer-events-none absolute flex flex-col items-center justify-center text-center transition-all duration-200 max-w-[90px]">
            {activeItem ? (
              <>
                <span
                  className="text-base font-extrabold leading-tight"
                  style={{ color: activeItem.color }}
                >
                  {activeItem.pct}%
                </span>
                <span className="text-[11px] font-bold text-slate-800 truncate max-w-[85px]">
                  {activeItem.name}
                </span>
                <span className="text-[10px] text-slate-500 font-medium">
                  {formatNumber(activeItem.value)} đơn
                </span>
              </>
            ) : (
              <>
                <span className="text-lg font-extrabold text-emerald-600 leading-tight">
                  {breakdown.matched.percentage}%
                </span>
                <span className="text-[10px] font-semibold text-slate-400 uppercase tracking-wider">
                  Khớp 100%
                </span>
              </>
            )}
          </div>
        </div>

        {/* Legend Detailed Stat List Cards */}
        <div className="flex flex-col gap-2.5 w-full md:w-1/2">
          {pieData.map((item, idx) => (
            <div
              key={idx}
              onMouseEnter={() => setHoveredIndex(idx)}
              onMouseLeave={() => setHoveredIndex(null)}
              className={
                "flex items-center justify-between rounded-xl border p-2.5 transition-all cursor-pointer " +
                (hoveredIndex === idx
                  ? "bg-blue-50/70 border-blue-200 shadow-sm"
                  : "bg-slate-50/60 border-slate-100 hover:bg-slate-100/80 hover:border-slate-200")
              }
            >
              <div className="flex items-center gap-2.5">
                <span
                  className="h-3 w-3 rounded-full shrink-0 shadow-xs"
                  style={{ backgroundColor: item.color }}
                />
                <span className="text-xs font-semibold text-slate-700">{item.fullName}</span>
              </div>
              <div className="text-right">
                <div className="text-xs font-bold text-slate-900">
                  {formatNumber(item.value)} đơn ({item.pct}%)
                </div>
                <div className="text-[11px] text-slate-500 font-mono">
                  GT: {formatCurrency(item.amount)}
                </div>
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
