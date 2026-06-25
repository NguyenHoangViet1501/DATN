"use client";

import type { CostRecord } from "@/features/cost/schemas/cost-import-schema";

const TH =
  "border-r border-b border-zinc-300 bg-zinc-100 px-3 py-2 text-left font-semibold whitespace-nowrap";

function cellCls(bg: string): string {
  return "border-r border-b border-zinc-100 px-3 py-2 align-top text-zinc-700 whitespace-nowrap " + bg;
}

function fmtNum(n: number | null): string {
  if (n == null) {
    return "—";
  }
  return n.toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}

/** Bảng dữ liệu giá vốn (6 cột) — 1 dòng = 1 line-item. */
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
            <th style={stickyHeadStyle} className={TH}>SUP_COST</th>
            <th style={stickyHeadStyle} className={TH}>SUP_SHIPPING_FEE</th>
          </tr>
        </thead>
        <tbody>
          {items.map((r, idx) => {
            const bg = idx % 2 === 0 ? "bg-white" : "bg-zinc-50/50";
            return (
              <tr key={`${r.orderId}|${r.packageId}|${r.burgerSku}|${r.supSku}|${idx}`} className="hover:bg-zinc-50/70">
                <td className={cellCls(bg) + " font-mono"}>{r.orderId ?? "—"}</td>
                <td className={cellCls(bg) + " font-mono"}>{r.packageId || "—"}</td>
                <td className={cellCls(bg) + " font-mono"}>{r.burgerSku ?? "—"}</td>
                <td className={cellCls(bg) + " font-mono"}>{r.supSku || "—"}</td>
                <td className={cellCls(bg) + " text-right"}>{fmtNum(r.supCost)}</td>
                <td className={cellCls(bg) + " text-right"}>{fmtNum(r.supShippingFee)}</td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}
