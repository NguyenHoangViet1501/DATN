"use client";

import type { ProfitRow } from "@/features/dashboard/schemas/cost-dashboard-schema";
import { formatCount, formatPct, formatUsd } from "./cost-format";

/** Bảng xếp hạng lợi nhuận gộp (seller / xưởng); biên dưới 20% tô đỏ. */
export function ProfitTable({ title, rows }: { title: string; rows: ProfitRow[] }) {
  return (
    <div className="rounded-xl border border-slate-100">
      <div className="border-b border-slate-100 px-3 py-2 text-sm font-semibold text-slate-800">
        {title}
      </div>
      <table className="w-full text-sm">
        <thead>
          <tr className="text-[11px] uppercase tracking-wide text-slate-500">
            <th className="px-3 py-1.5 text-left font-semibold">Tên</th>
            <th className="px-3 py-1.5 text-right font-semibold">Đơn</th>
            <th className="px-3 py-1.5 text-right font-semibold">Lợi nhuận</th>
            <th className="px-3 py-1.5 text-right font-semibold">Biên</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-slate-50">
          {rows.length === 0 ? (
            <tr>
              <td colSpan={4} className="px-3 py-6 text-center text-xs text-slate-400">
                Chưa đủ dữ liệu
              </td>
            </tr>
          ) : (
            rows.map((r) => (
              <tr key={r.key}>
                <td className="max-w-[140px] truncate px-3 py-1.5 text-slate-800" title={r.key}>
                  {r.key}
                </td>
                <td className="px-3 py-1.5 text-right text-slate-600">{formatCount(r.orders)}</td>
                <td className="px-3 py-1.5 text-right font-semibold text-slate-900">
                  {formatUsd(r.profit)}
                </td>
                <td
                  className={`px-3 py-1.5 text-right ${r.marginPct < 20 ? "text-red-600" : "text-emerald-600"}`}
                >
                  {formatPct(r.marginPct)}
                </td>
              </tr>
            ))
          )}
        </tbody>
      </table>
    </div>
  );
}
