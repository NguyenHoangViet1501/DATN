"use client";

import type { CostRecord } from "@/features/cost/schemas/cost-import-schema";

const TH =
  "border-r border-b border-zinc-300 bg-zinc-100 px-3 py-2 text-left font-semibold whitespace-nowrap";
const TH_CMS =
  "border-r border-b border-amber-300 bg-amber-100 px-3 py-2 text-left font-semibold whitespace-nowrap";
const TH_WS =
  "border-r border-b border-emerald-300 bg-emerald-100 px-3 py-2 text-left font-semibold whitespace-nowrap";

function cellCls(bg: string): string {
  return "border-r border-b border-zinc-100 px-3 py-2 align-top text-zinc-700 whitespace-nowrap " + bg;
}

/** Thiếu giá trị → "—" (giống bên đối soát doanh thu). */
function fmtNum(n: number | null | undefined): string {
  if (n == null) return "—";
  return n.toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}

function fmtText(s: string | null | undefined): string {
  return s == null || s === "" ? "—" : s;
}

/** ~0 → xám; lệch (≠0) → đỏ đậm (dung sai 0, đồng bộ đối soát doanh thu). */
function diffCls(n: number | null | undefined): string {
  if (n == null) return "";
  return Math.abs(n) < 0.005 ? "text-zinc-500" : "text-red-600 font-semibold";
}

/**
 * Bảng đối soát giá vốn. Cột CMS (vàng) từ report; cột xưởng (xanh) từ file template; kèm chênh lệch.
 * Khớp theo PackageID. Trường thiếu hiển thị "—".
 */
export function CostRecordsTable({ items }: { items: readonly CostRecord[] }) {
  const stickyHeadStyle = { position: "sticky", top: 0, zIndex: 30 } as const;

  return (
    <div className="max-h-[70vh] overflow-auto rounded-md border border-zinc-200">
      <table className="w-full border-separate border-spacing-0 text-xs">
        <thead>
          <tr style={{ height: 36 }}>
            <th style={stickyHeadStyle} className={TH}>S_ORDER_ID</th>
            <th style={stickyHeadStyle} className={TH}>PACKAGE_ID</th>
            <th style={stickyHeadStyle} className={TH}>BURGER_SKU</th>
            <th style={stickyHeadStyle} className={TH}>SUP_SKU</th>
            <th style={stickyHeadStyle} className={TH}>Partner</th>
            <th style={stickyHeadStyle} className={TH_CMS}>SUP_COST (CMS)</th>
            <th style={stickyHeadStyle} className={TH_WS}>Base xưởng</th>
            <th style={stickyHeadStyle} className={TH}>Chênh lệch base</th>
            <th style={stickyHeadStyle} className={TH_CMS}>SUP_SHIPPING_FEE (CMS)</th>
            <th style={stickyHeadStyle} className={TH_WS}>Shipping fee xưởng</th>
            <th style={stickyHeadStyle} className={TH}>Chênh lệch ship</th>
            <th style={stickyHeadStyle} className={TH}>Invoice no.</th>
          </tr>
        </thead>
        <tbody>
          {items.map((r, idx) => {
            const bg = idx % 2 === 0 ? "bg-white" : "bg-zinc-50/50";
            return (
              <tr
                key={`${r.orderId}|${r.packageId}|${r.burgerSku}|${r.supSku}|${idx}`}
                className="hover:bg-zinc-50/70"
              >
                <td className={cellCls(bg) + " font-mono"}>{fmtText(r.orderId)}</td>
                <td className={cellCls(bg) + " font-mono"}>{fmtText(r.packageId)}</td>
                <td className={cellCls(bg) + " font-mono"}>{fmtText(r.burgerSku)}</td>
                <td className={cellCls(bg) + " font-mono"}>{fmtText(r.supSku)}</td>
                <td className={cellCls(bg)}>{fmtText(r.partner)}</td>
                <td className={cellCls(bg) + " text-right"}>{fmtNum(r.supCost)}</td>
                <td className={cellCls(bg) + " text-right"}>{fmtNum(r.baseCost)}</td>
                <td className={cellCls(bg) + " text-right " + diffCls(r.baseDiff)}>
                  {fmtNum(r.baseDiff)}
                </td>
                <td className={cellCls(bg) + " text-right"}>{fmtNum(r.supShippingFee)}</td>
                <td className={cellCls(bg) + " text-right"}>{fmtNum(r.shippingFee)}</td>
                <td className={cellCls(bg) + " text-right " + diffCls(r.shipDiff)}>
                  {fmtNum(r.shipDiff)}
                </td>
                <td className={cellCls(bg)}>{fmtText(r.invoiceNo)}</td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}
