"use client";

import {
  Bar,
  BarChart,
  CartesianGrid,
  Legend,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import type {
  CostComponentDiff,
  CostKpi,
} from "@/features/dashboard/schemas/cost-dashboard-schema";
import { formatAxisUsd, formatCount, tooltipUsd } from "./cost-format";

const COMPONENT_LABELS: Record<CostComponentDiff["component"], string> = {
  BASE: "Base",
  SHIP: "Ship",
  LABEL: "Label",
  TAX: "Tax",
};

const STATUS = [
  { key: "matched", label: "Khớp", color: "bg-emerald-500" },
  { key: "mismatch", label: "Lệch", color: "bg-red-500" },
  { key: "noInfo", label: "Chưa có hoá đơn", color: "bg-slate-400" },
  { key: "missingPrice", label: "Thiếu giá", color: "bg-amber-500" },
] as const;

/**
 * Xưởng hay tính sai ở khoản nào (Base / Ship / Label / Tax) + phân bố trạng thái kiện.
 */
export function CostComponentPanel({
  components,
  kpi,
  isLoading,
}: {
  components: CostComponentDiff[];
  kpi: CostKpi | undefined;
  isLoading: boolean;
}) {
  if (isLoading || !kpi) {
    return <div className="h-[380px] animate-pulse rounded-2xl bg-slate-100/70" />;
  }
  const data = components.map((c) => ({ ...c, label: COMPONENT_LABELS[c.component] }));
  const total = Math.max(kpi.packages, 1);
  return (
    <div className="flex h-full flex-col gap-4 rounded-2xl border border-slate-200/80 bg-white p-5 shadow-sm">
      <div>
        <h2 className="text-base font-bold text-slate-900">Chênh lệch theo khoản</h2>
        <p className="text-xs text-slate-500">Xưởng hay tính sai ở đâu</p>
      </div>
      <div className="h-[170px]">
        <ResponsiveContainer width="100%" height="100%">
          <BarChart data={data} margin={{ top: 4, right: 4, left: -18, bottom: 0 }}>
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
              tick={{ fill: "#64748b", fontSize: 11 }}
            />
            <Tooltip
              formatter={tooltipUsd}
              contentStyle={{ borderRadius: "12px", fontSize: "12px" }}
            />
            <Legend iconType="circle" wrapperStyle={{ fontSize: "11px" }} />
            <Bar dataKey="overcharged" name="Tính thừa" fill="#ef4444" radius={[4, 4, 0, 0]} />
            <Bar dataKey="undercharged" name="Tính thiếu" fill="#f59e0b" radius={[4, 4, 0, 0]} />
          </BarChart>
        </ResponsiveContainer>
      </div>

      <div>
        <p className="mb-1.5 text-xs font-semibold text-slate-600">
          Trạng thái {formatCount(kpi.packages)} kiện
        </p>
        <div className="flex h-2.5 overflow-hidden rounded-full bg-slate-100">
          {STATUS.map((s) => (
            <div
              key={s.key}
              className={s.color}
              style={{ width: `${(kpi[s.key] / total) * 100}%` }}
            />
          ))}
        </div>
        <div className="mt-2 grid grid-cols-2 gap-x-3 gap-y-1 text-xs text-slate-600">
          {STATUS.map((s) => (
            <span key={s.key} className="flex items-center gap-1.5">
              <span className={`h-2 w-2 rounded-full ${s.color}`} />
              {s.label}: <strong className="text-slate-800">{formatCount(kpi[s.key])}</strong>
            </span>
          ))}
        </div>
      </div>
    </div>
  );
}
