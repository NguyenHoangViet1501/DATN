"use client";

import { Building2, Trophy } from "lucide-react";
import {
  type FactoryAnalytics,
  type SellerAnalytics,
} from "@/features/dashboard/schemas/dashboard-schema";

interface TopPerformanceTablesProps {
  topSellers: SellerAnalytics[];
  factories: FactoryAnalytics[];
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

/** Chỉ thêm "+" khi dương — số âm đã có sẵn dấu "-" từ Intl.NumberFormat. */
function formatSignedCurrency(amount: number): string {
  return (amount > 0 ? "+" : "") + formatCurrency(amount);
}

export function TopPerformanceTables({
  topSellers,
  factories,
  isLoading = false,
}: TopPerformanceTablesProps) {
  if (isLoading) {
    return (
      <div className="grid grid-cols-1 gap-5 lg:grid-cols-2">
        <div className="h-72 animate-pulse rounded-2xl border border-slate-200 bg-slate-50" />
        <div className="h-72 animate-pulse rounded-2xl border border-slate-200 bg-slate-50" />
      </div>
    );
  }

  return (
    <div className="grid grid-cols-1 gap-5 lg:grid-cols-2">
      {/* 1. TOP SELLERS LEADERBOARD */}
      <div className="flex flex-col gap-3 rounded-2xl border border-slate-200/80 bg-white p-5 shadow-sm">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-blue-50 text-blue-600">
              <Trophy className="h-4 w-4" />
            </div>
            <div>
              <h2 className="text-base font-bold text-slate-900">
                Top Seller Theo Báo Cáo Đối Soát
              </h2>
              <p className="text-xs text-slate-500">
                Buyer Paid Tự Tính, CMS và Chênh lệch Tier T6-T0
              </p>
            </div>
          </div>
          <span className="rounded-full bg-blue-50 px-2.5 py-1 text-xs font-semibold text-blue-700">
            Top {topSellers.length} Sellers
          </span>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-slate-100 text-slate-400 font-medium">
                <th className="pb-2.5 pt-1 font-semibold">Seller</th>
                <th className="pb-2.5 pt-1 text-right font-semibold">Buyer Paid Tự Tính</th>
                <th className="pb-2.5 pt-1 text-right font-semibold">Buyer Paid CMS</th>
                <th className="pb-2.5 pt-1 text-right font-semibold">Tier T6-T0 Diff</th>
                <th className="pb-2.5 pt-1 text-right font-semibold">Tỷ Trọng</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {topSellers.map((seller, idx) => (
                <tr key={seller.sellerId} className="hover:bg-slate-50/70 transition-colors">
                  <td className="py-2.5">
                    <div className="flex items-center gap-2">
                      <span className="flex h-5 w-5 items-center justify-center rounded-full bg-slate-100 text-[11px] font-bold text-slate-600">
                        {idx + 1}
                      </span>
                      <div>
                        <div className="font-semibold text-slate-800">{seller.sellerId}</div>
                        <div className="text-[11px] text-slate-400 max-w-[140px] truncate">
                          {seller.sellerEmail}
                        </div>
                      </div>
                    </div>
                  </td>
                  <td className="py-2.5 text-right font-bold text-slate-900">
                    {formatCurrency(seller.buyerPaidSelf)}
                  </td>
                  <td className="py-2.5 text-right font-medium text-emerald-700">
                    {formatCurrency(seller.buyerPaidCms)}
                  </td>
                  <td className="py-2.5 text-right font-medium text-amber-600">
                    {formatSignedCurrency(seller.tierDiffT6T0)}
                  </td>
                  <td className="py-2.5 text-right">
                    <div className="flex items-center justify-end gap-1.5">
                      <div className="w-12 h-1.5 rounded-full bg-slate-100 overflow-hidden">
                        <div
                          className="h-full bg-blue-600 rounded-full"
                          style={{ width: `${Math.min(seller.revenueSharePct * 3, 100)}%` }}
                        />
                      </div>
                      <span className="font-semibold text-slate-600 text-[11px]">
                        {seller.revenueSharePct}%
                      </span>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {/* 2. FACTORY PERFORMANCE TABLE */}
      <div className="flex flex-col gap-3 rounded-2xl border border-slate-200/80 bg-white p-5 shadow-sm">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-amber-50 text-amber-600">
              <Building2 className="h-4 w-4" />
            </div>
            <div>
              <h2 className="text-base font-bold text-slate-900">
                Báo Cáo Nhóm Xưởng Sản Xuất (Sup)
              </h2>
              <p className="text-xs text-slate-500">
                Sản lượng, chi phí sản xuất và số liệu refund xưởng
              </p>
            </div>
          </div>
          <span className="rounded-full bg-amber-50 px-2.5 py-1 text-xs font-semibold text-amber-700">
            {factories.length} Xưởng In
          </span>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-slate-100 text-slate-400 font-medium">
                <th className="pb-2.5 pt-1 font-semibold">Xưởng Partner</th>
                <th className="pb-2.5 pt-1 text-right font-semibold">Sản Lượng Ròng</th>
                <th className="pb-2.5 pt-1 text-right font-semibold">Doanh Thu Xưởng ($)</th>
                <th className="pb-2.5 pt-1 text-right font-semibold">Refund Xưởng</th>
                <th className="pb-2.5 pt-1 text-right font-semibold">Refund Rate</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {factories.map((factory) => (
                <tr key={factory.partnerName} className="hover:bg-slate-50/70 transition-colors">
                  <td className="py-2.5 font-bold text-slate-800">
                    <div className="flex items-center gap-2">
                      <span className="h-2 w-2 rounded-full bg-amber-500" />
                      {factory.partnerName}
                    </div>
                  </td>
                  <td className="py-2.5 text-right font-semibold text-slate-700">
                    {formatNumber(factory.netQuantity)}{" "}
                    <span className="text-[11px] font-normal text-slate-400">sp</span>
                  </td>
                  <td className="py-2.5 text-right font-bold text-slate-900">
                    {formatCurrency(factory.netRevenue)}
                  </td>
                  <td className="py-2.5 text-right font-medium text-red-600">
                    {factory.refundQuantity} ({formatCurrency(factory.amountRefund)})
                  </td>
                  <td className="py-2.5 text-right">
                    <span
                      className={
                        "inline-flex items-center rounded-md px-2 py-0.5 text-[11px] font-bold " +
                        (factory.refundRatePct < 0.5
                          ? "bg-emerald-50 text-emerald-700"
                          : factory.refundRatePct < 0.8
                            ? "bg-amber-50 text-amber-700"
                            : "bg-red-50 text-red-700")
                      }
                    >
                      {factory.refundRatePct}%
                    </span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
