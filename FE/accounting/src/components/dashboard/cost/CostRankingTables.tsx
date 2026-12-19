"use client";

import type { ReactNode } from "react";
import type {
  CostInvoiceRow,
  CostWorkshopRow,
} from "@/features/dashboard/schemas/cost-dashboard-schema";
import { formatCount, formatPct, formatUsd, formatUsdCents } from "./cost-format";

function Panel({
  title,
  subtitle,
  children,
}: {
  title: string;
  subtitle: string;
  children: ReactNode;
}) {
  return (
    <div className="flex flex-col gap-3 rounded-2xl border border-slate-200/80 bg-white p-5 shadow-sm">
      <div>
        <h2 className="text-base font-bold text-slate-900">{title}</h2>
        <p className="text-xs text-slate-500">{subtitle}</p>
      </div>
      <div className="overflow-x-auto">{children}</div>
    </div>
  );
}

const TH = "px-2 py-2 text-left text-[11px] font-semibold uppercase tracking-wide text-slate-500";
const TD = "px-2 py-2 text-sm text-slate-700";

function Empty({ cols, text }: { cols: number; text: string }) {
  return (
    <tr>
      <td colSpan={cols} className="px-2 py-8 text-center text-sm text-slate-400">
        {text}
      </td>
    </tr>
  );
}

/** Xưởng xếp theo tiền tính thừa — xưởng nào cần làm việc lại. */
export function CostWorkshopTable({ rows }: { rows: CostWorkshopRow[] }) {
  return (
    <Panel
      title="Xưởng tính sai nhiều nhất"
      subtitle="Xếp theo tiền xưởng tính thừa, rồi tỷ lệ kiện lệch"
    >
      <table className="w-full min-w-[520px]">
        <thead className="border-b border-slate-100">
          <tr>
            <th className={TH}>Xưởng</th>
            <th className={`${TH} text-right`}>Kiện</th>
            <th className={`${TH} text-right`}>Kiện lệch</th>
            <th className={`${TH} text-right`}>Xưởng tính</th>
            <th className={`${TH} text-right`}>Tính thừa</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-slate-50">
          {rows.length === 0 ? (
            <Empty cols={5} text="Không có kiện nào trong kỳ" />
          ) : (
            rows.map((r) => (
              <tr key={r.workshop} className="hover:bg-slate-50/70">
                <td className={`${TD} font-medium text-slate-900`}>{r.workshop}</td>
                <td className={`${TD} text-right`}>{formatCount(r.packages)}</td>
                <td className={`${TD} text-right`}>
                  {formatCount(r.mismatch)}{" "}
                  <span className={r.mismatchRatePct > 10 ? "text-red-600" : "text-slate-400"}>
                    ({formatPct(r.mismatchRatePct)})
                  </span>
                </td>
                <td className={`${TD} text-right`}>{formatUsd(r.workshopTotal)}</td>
                <td
                  className={`${TD} text-right font-semibold ${r.overcharged > 0 ? "text-red-600" : "text-slate-400"}`}
                >
                  {formatUsdCents(r.overcharged)}
                </td>
              </tr>
            ))
          )}
        </tbody>
      </table>
    </Panel>
  );
}

/** Hoá đơn có kiện lệch — danh sách để gửi khiếu nại xưởng. */
export function CostInvoiceTable({ rows }: { rows: CostInvoiceRow[] }) {
  return (
    <Panel
      title="Hoá đơn cần khiếu nại"
      subtitle="Hoá đơn có kiện lệch, xếp theo tiền xưởng tính thừa"
    >
      <table className="w-full min-w-[520px]">
        <thead className="border-b border-slate-100">
          <tr>
            <th className={TH}>Số hoá đơn</th>
            <th className={TH}>Xưởng</th>
            <th className={`${TH} text-right`}>Kiện lệch</th>
            <th className={`${TH} text-right`}>Tính thừa</th>
            <th className={`${TH} text-right`}>Chênh lệch ròng</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-slate-50">
          {rows.length === 0 ? (
            <Empty cols={5} text="Không có hoá đơn nào lệch trong kỳ" />
          ) : (
            rows.map((r) => (
              <tr key={r.invoiceNo} className="hover:bg-slate-50/70">
                <td className={`${TD} font-mono text-xs text-slate-900`}>{r.invoiceNo}</td>
                <td className={TD}>{r.workshop}</td>
                <td className={`${TD} text-right`}>
                  {formatCount(r.mismatch)} / {formatCount(r.packages)}
                </td>
                <td className={`${TD} text-right font-semibold text-red-600`}>
                  {formatUsdCents(r.overcharged)}
                </td>
                <td
                  className={`${TD} text-right ${r.netDiff < 0 ? "text-red-600" : "text-amber-600"}`}
                >
                  {formatUsdCents(r.netDiff)}
                </td>
              </tr>
            ))
          )}
        </tbody>
      </table>
    </Panel>
  );
}
