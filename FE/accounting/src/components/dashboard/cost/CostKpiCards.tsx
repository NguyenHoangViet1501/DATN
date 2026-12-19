"use client";

import type { ReactNode } from "react";
import {
  AlertTriangle,
  CheckCircle2,
  Factory,
  Receipt,
  RotateCcw,
  TrendingDown,
} from "lucide-react";
import type { CostKpi } from "@/features/dashboard/schemas/cost-dashboard-schema";
import { formatChange, formatCount, formatPct, formatUsd, formatUsdCents } from "./cost-format";

interface CardProps {
  title: string;
  value: string;
  hint: ReactNode;
  icon: ReactNode;
  tone: "blue" | "indigo" | "red" | "amber" | "emerald" | "violet";
  change?: string | null | undefined;
  /** true = tăng là xấu (vd tiền xưởng tính thừa tăng) → tô đỏ khi dương. */
  upIsBad?: boolean;
}

const TONES: Record<CardProps["tone"], string> = {
  blue: "bg-blue-50 text-blue-600",
  indigo: "bg-indigo-50 text-indigo-600",
  red: "bg-red-50 text-red-600",
  amber: "bg-amber-50 text-amber-600",
  emerald: "bg-emerald-50 text-emerald-600",
  violet: "bg-violet-50 text-violet-600",
};

function Card({ title, value, hint, icon, tone, change, upIsBad = false }: CardProps) {
  const positive = change !== null && change !== undefined && change.startsWith("+");
  const bad = upIsBad ? positive : !positive;
  return (
    <div className="flex flex-col justify-between rounded-2xl border border-slate-200/80 bg-white p-4 shadow-sm">
      <div className="flex items-start justify-between gap-2">
        <span className="text-xs font-semibold uppercase tracking-wider text-slate-500">
          {title}
        </span>
        <span
          className={`flex h-9 w-9 shrink-0 items-center justify-center rounded-xl ${TONES[tone]}`}
        >
          {icon}
        </span>
      </div>
      <div className="mt-3 text-xl font-bold tracking-tight text-slate-900 sm:text-2xl">
        {value}
      </div>
      <div className="mt-1 flex items-center justify-between gap-2 text-xs text-slate-500">
        <span className="truncate">{hint}</span>
        {change ? (
          <span
            title="So với kỳ liền trước cùng độ dài"
            className={`rounded-md px-1.5 py-0.5 font-bold ${bad ? "bg-red-50 text-red-600" : "bg-emerald-50 text-emerald-600"}`}
          >
            {change}
          </span>
        ) : null}
      </div>
    </div>
  );
}

/** 6 chỉ số chính của đối soát giá vốn (cộng theo kiện). */
export function CostKpiCards({ kpi, isLoading }: { kpi: CostKpi | undefined; isLoading: boolean }) {
  if (isLoading || !kpi) {
    return (
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-6">
        {Array.from({ length: 6 }).map((_, i) => (
          <div key={i} className="h-32 animate-pulse rounded-2xl bg-slate-100/70" />
        ))}
      </div>
    );
  }
  return (
    <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-6">
      <Card
        title="Xưởng tính"
        value={formatUsd(kpi.workshopTotal)}
        hint="Tổng tiền trên hoá đơn xưởng"
        icon={<Factory className="h-5 w-5" />}
        tone="blue"
        change={formatChange(kpi.workshopTotalChangePct)}
        upIsBad
      />
      <Card
        title="Tự tính"
        value={formatUsd(kpi.selfTotal)}
        hint="Theo bảng giá trả sup"
        icon={<Receipt className="h-5 w-5" />}
        tone="indigo"
      />
      <Card
        title="Xưởng tính thừa"
        value={formatUsdCents(kpi.overcharged)}
        hint="Có thể đòi lại xưởng"
        icon={<AlertTriangle className="h-5 w-5" />}
        tone="red"
        change={formatChange(kpi.overchargedChangePct)}
        upIsBad
      />
      <Card
        title="Xưởng tính thiếu"
        value={formatUsdCents(kpi.undercharged)}
        hint="Xưởng có thể đòi thêm"
        icon={<TrendingDown className="h-5 w-5" />}
        tone="amber"
      />
      <Card
        title="Tỷ lệ kiện khớp"
        value={formatPct(kpi.matchRatePct)}
        hint={`${formatCount(kpi.matched)} / ${formatCount(kpi.packages)} kiện`}
        icon={<CheckCircle2 className="h-5 w-5" />}
        tone="emerald"
        change={formatChange(kpi.matchRateChangePts, " điểm")}
      />
      <Card
        title="Refund xưởng"
        value={formatUsdCents(kpi.refundTotal)}
        hint="Tiền xưởng đã hoàn"
        icon={<RotateCcw className="h-5 w-5" />}
        tone="violet"
      />
    </div>
  );
}
