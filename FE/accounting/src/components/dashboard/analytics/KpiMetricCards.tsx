"use client";

import {
  AlertTriangle,
  Building2,
  CheckCircle2,
  DollarSign,
  Sparkles,
  TrendingDown,
  TrendingUp,
  Zap,
} from "lucide-react";
import { type KpiSummary } from "@/features/dashboard/schemas/dashboard-schema";

interface KpiMetricCardsProps {
  kpi?: KpiSummary | undefined;
  isLoading?: boolean | undefined;
}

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

/**
 * Tiền có dấu tường minh. `Intl.NumberFormat` đã tự sinh dấu "-" cho số âm nên CHỈ thêm "+" khi
 * dương — hardcode "+" sẽ ra chuỗi "+-$1,890".
 */
function formatSignedCurrency(amount: number): string {
  return (amount > 0 ? "+" : "") + formatCurrency(amount);
}

export function KpiMetricCards({ kpi, isLoading = false }: KpiMetricCardsProps) {
  if (isLoading || !kpi) {
    return (
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-6">
        {Array.from({ length: 6 }).map((_, i) => (
          <div
            key={i}
            className="h-32 animate-pulse rounded-2xl border border-slate-100 bg-slate-100/60 p-4"
          />
        ))}
      </div>
    );
  }

  return (
    <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-6">
      {/* 1. BUYER PAID THỰC TẾ */}
      <div className="group relative overflow-hidden rounded-2xl border border-slate-200/80 bg-white p-4 shadow-sm transition-all duration-300 hover:-translate-y-1 hover:shadow-md hover:border-blue-300">
        <div className="absolute top-0 right-0 h-24 w-24 translate-x-6 -translate-y-6 rounded-full bg-blue-50/60 blur-xl transition-all group-hover:bg-blue-100/80" />
        <div className="flex items-center justify-between">
          <span className="text-xs font-semibold uppercase tracking-wider text-slate-500">
            Buyer Paid Thực Tế
          </span>
          <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-blue-50 text-blue-600 group-hover:bg-blue-600 group-hover:text-white transition-colors">
            <DollarSign className="h-5 w-5" />
          </div>
        </div>
        <div className="mt-3">
          <div className="text-xl font-bold tracking-tight text-slate-900 sm:text-2xl">
            {formatCurrency(kpi.buyerPaidActualTotal)}
          </div>
          <div className="mt-1 flex items-center justify-between text-xs">
            <span className="text-slate-500 max-w-[120px] truncate">Từ Sale Report</span>
            <span
              className={
                "inline-flex items-center gap-0.5 font-bold px-1.5 py-0.5 rounded-md " +
                (kpi.revenueGrowthPct < 0
                  ? "text-red-600 bg-red-50"
                  : "text-emerald-600 bg-emerald-50")
              }
              title="So với kỳ liền trước cùng độ dài"
            >
              {kpi.revenueGrowthPct < 0 ? (
                <TrendingDown className="h-3 w-3" />
              ) : (
                <TrendingUp className="h-3 w-3" />
              )}
              {kpi.revenueGrowthPct > 0 ? "+" : ""}
              {kpi.revenueGrowthPct}%
            </span>
          </div>
        </div>
      </div>

      {/* 2. BUYER PAID TỰ TÍNH */}
      <div className="group relative overflow-hidden rounded-2xl border border-slate-200/80 bg-white p-4 shadow-sm transition-all duration-300 hover:-translate-y-1 hover:shadow-md hover:border-indigo-300">
        <div className="absolute top-0 right-0 h-24 w-24 translate-x-6 -translate-y-6 rounded-full bg-indigo-50/60 blur-xl transition-all group-hover:bg-indigo-100/80" />
        <div className="flex items-center justify-between">
          <span className="text-xs font-semibold uppercase tracking-wider text-slate-500">
            Buyer Paid Tự Tính
          </span>
          <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-indigo-50 text-indigo-600 group-hover:bg-indigo-600 group-hover:text-white transition-colors">
            <Sparkles className="h-5 w-5" />
          </div>
        </div>
        <div className="mt-3">
          <div className="text-xl font-bold tracking-tight text-slate-900 sm:text-2xl">
            {formatCurrency(kpi.buyerPaidSelfTotal)}
          </div>
          <div className="mt-1 flex items-center justify-between text-xs">
            <span className="text-slate-500">Tier hiện tại</span>
            <span className="font-semibold text-indigo-700 bg-indigo-50 px-1.5 py-0.5 rounded-md">
              Hệ thống
            </span>
          </div>
        </div>
      </div>

      {/* 3. CHÊNH LỆCH CL (ACTUAL - SELF) */}
      <div className="group relative overflow-hidden rounded-2xl border border-slate-200/80 bg-white p-4 shadow-sm transition-all duration-300 hover:-translate-y-1 hover:shadow-md hover:border-emerald-300">
        <div className="absolute top-0 right-0 h-24 w-24 translate-x-6 -translate-y-6 rounded-full bg-emerald-50/60 blur-xl transition-all group-hover:bg-emerald-100/80" />
        <div className="flex items-center justify-between">
          <span className="text-xs font-semibold uppercase tracking-wider text-slate-500">
            Chênh Lệch CL (Đơn V3)
          </span>
          <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-emerald-50 text-emerald-600 group-hover:bg-emerald-600 group-hover:text-white transition-colors">
            <Zap className="h-5 w-5" />
          </div>
        </div>
        <div className="mt-3">
          <div className="text-xl font-bold tracking-tight text-emerald-700 sm:text-2xl">
            {formatSignedCurrency(kpi.buyerPaidClTotal)}
          </div>
          <div className="mt-1 flex items-center justify-between text-xs">
            <span className="text-slate-500">Thực tế − Tự tính</span>
            <span className="font-bold text-emerald-800 bg-emerald-100/80 px-1.5 py-0.5 rounded-md">
              CL Total
            </span>
          </div>
        </div>
      </div>

      {/* 4. CHÊNH LỆCH TIER T6 - T0 */}
      <div className="group relative overflow-hidden rounded-2xl border border-slate-200/80 bg-white p-4 shadow-sm transition-all duration-300 hover:-translate-y-1 hover:shadow-md hover:border-amber-300">
        <div className="absolute top-0 right-0 h-24 w-24 translate-x-6 -translate-y-6 rounded-full bg-amber-50/60 blur-xl transition-all group-hover:bg-amber-100/80" />
        <div className="flex items-center justify-between">
          <span className="text-xs font-semibold uppercase tracking-wider text-slate-500">
            Chênh Lệch Tier T6-T0
          </span>
          <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-amber-50 text-amber-600 group-hover:bg-amber-600 group-hover:text-white transition-colors">
            <TrendingUp className="h-5 w-5" />
          </div>
        </div>
        <div className="mt-3">
          <div className="text-xl font-bold tracking-tight text-amber-700 sm:text-2xl">
            {formatSignedCurrency(kpi.tierDiffT6T0Total)}
          </div>
          <div className="mt-1 flex items-center justify-between text-xs">
            <span className="text-slate-500">Ưu đãi Tier 6</span>
            <span className="font-semibold text-amber-800 bg-amber-100/80 px-1.5 py-0.5 rounded-md">
              Σ (T0 - T6)
            </span>
          </div>
        </div>
      </div>

      {/* 5. CHI PHÍ XƯỞNG RÒNG */}
      <div className="group relative overflow-hidden rounded-2xl border border-slate-200/80 bg-white p-4 shadow-sm transition-all duration-300 hover:-translate-y-1 hover:shadow-md hover:border-purple-300">
        <div className="absolute top-0 right-0 h-24 w-24 translate-x-6 -translate-y-6 rounded-full bg-purple-50/60 blur-xl transition-all group-hover:bg-purple-100/80" />
        <div className="flex items-center justify-between">
          <span className="text-xs font-semibold uppercase tracking-wider text-slate-500">
            Doanh Thu (sau Refund)
          </span>
          <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-purple-50 text-purple-600 group-hover:bg-purple-600 group-hover:text-white transition-colors">
            <Building2 className="h-5 w-5" />
          </div>
        </div>
        <div className="mt-3">
          <div className="text-xl font-bold tracking-tight text-slate-900 sm:text-2xl">
            {formatCurrency(kpi.factoryRevenueNetTotal)}
          </div>
          <div className="mt-1 flex items-center justify-between text-xs">
            <span className="text-slate-500">Refund xưởng:</span>
            <span className="font-bold text-purple-700 bg-purple-50 px-1.5 py-0.5 rounded-md">
              {formatCurrency(kpi.factoryRefundTotal)}
            </span>
          </div>
        </div>
      </div>

      {/* 6. TỔNG ĐƠN & TỶ LỆ KHỚP */}
      <div className="group relative overflow-hidden rounded-2xl border border-slate-200/80 bg-white p-4 shadow-sm transition-all duration-300 hover:-translate-y-1 hover:shadow-md hover:border-rose-300">
        <div className="absolute top-0 right-0 h-24 w-24 translate-x-6 -translate-y-6 rounded-full bg-rose-50/60 blur-xl transition-all group-hover:bg-rose-100/80" />
        <div className="flex items-center justify-between">
          <span className="text-xs font-semibold uppercase tracking-wider text-slate-500">
            Tỷ Lệ Khớp 100%
          </span>
          <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-rose-50 text-rose-600 group-hover:bg-rose-600 group-hover:text-white transition-colors">
            {kpi.mismatchedOrders > 0 ? (
              <AlertTriangle className="h-5 w-5" />
            ) : (
              <CheckCircle2 className="h-5 w-5" />
            )}
          </div>
        </div>
        <div className="mt-3">
          <div className="text-xl font-bold tracking-tight text-slate-900 sm:text-2xl">
            {kpi.matchRatePct}% <span className="text-xs font-normal text-slate-500">khớp</span>
          </div>
          <div className="mt-1 flex items-center justify-between text-xs">
            <span className="text-slate-500">Tổng: {formatNumber(kpi.totalOrders)}</span>
            <span className="font-bold text-rose-700 bg-rose-50 px-1.5 py-0.5 rounded-md">
              {formatNumber(kpi.mismatchedOrders)} đơn lệch
            </span>
          </div>
        </div>
      </div>
    </div>
  );
}
