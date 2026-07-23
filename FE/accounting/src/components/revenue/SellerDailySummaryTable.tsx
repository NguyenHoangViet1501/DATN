"use client";

import { useMemo, useState, Fragment } from "react";
import { Search } from "lucide-react";
import type { SellerDailySummary } from "@/features/revenue/schemas/reconciliation-schema";

interface SellerDailySummaryTableProps {
  items: readonly SellerDailySummary[];
}

export function SellerDailySummaryTable({ items }: SellerDailySummaryTableProps) {
  const [sellerSearch, setSellerSearch] = useState("");

  const filteredAndSortedItems = useMemo(() => {
    let filtered = [...items];
    if (sellerSearch.trim()) {
      const q = sellerSearch.toLowerCase().trim();
      filtered = filtered.filter((item) => item.sellerId?.toLowerCase().includes(q));
    }
    return filtered.sort((a, b) => {
      const sComp = (a.sellerId ?? "").localeCompare(b.sellerId ?? "");
      if (sComp !== 0) return sComp;
      return (a.day ?? "").localeCompare(b.day ?? "");
    });
  }, [items, sellerSearch]);

  const sellerGroups = useMemo(() => {
    const groups: { sellerId: string; note: string; items: SellerDailySummary[] }[] = [];
    let currentGroup: { sellerId: string; note: string; items: SellerDailySummary[] } | null = null;
    for (const item of filteredAndSortedItems) {
      const sId = item.sellerId ?? "—";
      if (!currentGroup || currentGroup.sellerId !== sId) {
        currentGroup = { sellerId: sId, note: item.note ?? "", items: [] };
        groups.push(currentGroup);
      }
      currentGroup.items.push(item);
    }
    return groups;
  }, [filteredAndSortedItems]);

  const totals = useMemo(() => {
    let selfSum = 0;
    let diffSum = 0;
    for (const item of filteredAndSortedItems) {
      selfSum += item.buyerPaidSelf ?? 0;
      diffSum += item.diff ?? 0;
    }
    return { self: selfSum, diff: diffSum };
  }, [filteredAndSortedItems]);

  const formatDay = (isoDate: string) => {
    const parts = isoDate.split("-");
    return parts.length === 3 ? `${parts[2]}/${parts[1]}/${parts[0]}` : isoDate;
  };

  const stickyHeadStyle = { position: "sticky", top: 0, zIndex: 30 } as const;
  const stickyTotalStyle = { position: "sticky", top: 36, zIndex: 20 } as const;

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-zinc-200/80 bg-white p-4 shadow-2xs">
        <div className="relative min-w-[220px]">
          <Search className="absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-zinc-400" />
          <input
            type="search"
            value={sellerSearch}
            onChange={(e) => setSellerSearch(e.target.value)}
            placeholder="Tìm Seller ID..."
            className="w-full rounded-lg border border-zinc-200 bg-white pl-9 pr-3 py-1.5 text-sm text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/20"
          />
        </div>

        <span className="text-xs text-zinc-500">
          Hiển thị: <strong className="font-semibold text-zinc-800">{filteredAndSortedItems.length}</strong> dòng dữ liệu (<strong className="font-semibold text-zinc-800">{sellerGroups.length}</strong> Sellers)
        </span>
      </div>

      {filteredAndSortedItems.length === 0 ? (
        <div className="flex h-32 flex-col items-center justify-center gap-1 rounded-xl border border-dashed border-zinc-200 p-6 text-center text-sm text-zinc-500">
          <p>Không có dữ liệu hiển thị.</p>
        </div>
      ) : (
        <div className="max-h-[72vh] overflow-auto rounded-xl border border-zinc-200/80 bg-white shadow-xs">
          <table className="w-full border-separate border-spacing-0 text-xs table-fixed">
            <colgroup>
              <col style={{ width: "15%" }} />
              <col style={{ width: "15%" }} />
              <col style={{ width: "20%" }} />
              <col style={{ width: "20%" }} />
              <col style={{ width: "30%" }} />
            </colgroup>
            <thead>
              <tr className="h-[36px] bg-slate-100 text-slate-800 font-bold">
                <th style={stickyHeadStyle} className="border-r border-b border-zinc-200 bg-slate-100 px-3 py-2.5 text-left whitespace-nowrap shadow-2xs">
                  Seller
                </th>
                <th style={stickyHeadStyle} className="border-r border-b border-zinc-200 bg-slate-100 px-3 py-2.5 text-left whitespace-nowrap shadow-2xs">
                  Ngày
                </th>
                <th style={stickyHeadStyle} className="border-r border-b border-zinc-200 bg-slate-100 px-3 py-2.5 text-right whitespace-nowrap shadow-2xs">
                  Tự tính
                </th>
                <th style={stickyHeadStyle} className="border-r border-b border-zinc-200 bg-slate-100 px-3 py-2.5 text-right whitespace-nowrap shadow-2xs">
                  Chênh lệch
                </th>
                <th style={stickyHeadStyle} className="border-r border-b border-zinc-200 bg-slate-100 px-3 py-2.5 text-left whitespace-nowrap shadow-2xs">
                  Ghi chú
                </th>
              </tr>

              {/* Hàng TỔNG CỘNG nằm ngay dưới Header (Top Sticky Row 2) */}
              <tr className="h-[36px] bg-amber-100 text-slate-900 font-bold border-b border-zinc-300">
                <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-left whitespace-nowrap font-bold">
                  TỔNG CỘNG
                </td>
                <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-left whitespace-nowrap font-bold">
                  Total
                </td>
                <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right whitespace-nowrap font-mono text-brand-navy">
                  {fmtNum(totals.self)}
                </td>
                <td
                  style={stickyTotalStyle}
                  className={`border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right whitespace-nowrap font-mono ${
                    Math.abs(totals.diff) >= 0.005 ? "text-red-600 font-bold" : "text-zinc-500"
                  }`}
                >
                  {fmtDiff(totals.diff)}
                </td>
                <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-left whitespace-nowrap">
                </td>
              </tr>
            </thead>
            <tbody className="divide-y divide-zinc-100">
              {sellerGroups.map((group, groupIndex) => {
                const isEvenSeller = groupIndex % 2 === 0;
                const bgClass = isEvenSeller ? "bg-white" : "bg-orange-50/30";

                return (
                  <Fragment key={group.sellerId}>
                    {group.items.map((item, itemIndex) => {
                      const formattedDayStr = formatDay(item.day);
                      const valSelf = item.buyerPaidSelf;
                      const valDiff = item.diff;
                      const isDiffNonZero = valDiff !== undefined && valDiff !== null && Math.abs(valDiff) >= 0.005;

                      return (
                        <tr key={`${item.day}-${itemIndex}`} className="hover:bg-orange-50/60 transition-colors">
                          {itemIndex === 0 && (
                            <td
                              rowSpan={group.items.length}
                              className={`border-r border-b border-zinc-200 px-3 py-2 font-mono text-zinc-800 font-bold align-middle text-left whitespace-nowrap ${bgClass}`}
                            >
                              {group.sellerId}
                            </td>
                          )}
                          <td className={`border-r border-b border-zinc-200 px-3 py-2 text-zinc-800 whitespace-nowrap ${bgClass}`}>
                            {formattedDayStr}
                          </td>
                          <td className={`border-r border-b border-zinc-200 px-3 py-2 text-right font-mono text-zinc-800 whitespace-nowrap ${bgClass}`}>
                            {valSelf !== undefined && valSelf !== null ? fmtNum(valSelf) : "—"}
                          </td>
                          <td
                            className={`border-r border-b border-zinc-200 px-3 py-2 text-right font-mono whitespace-nowrap ${bgClass} ${
                              isDiffNonZero ? "text-red-600 font-bold" : "text-zinc-400"
                            }`}
                          >
                            {valDiff !== undefined && valDiff !== null ? (isDiffNonZero ? fmtDiff(valDiff) : "—") : "—"}
                          </td>
                          {itemIndex === 0 && (
                            <td
                              rowSpan={group.items.length}
                              className={`border-r border-b border-zinc-200 px-3 py-2 text-zinc-600 align-top text-left whitespace-pre-wrap break-words ${bgClass}`}
                            >
                              {group.note || <span className="text-zinc-300 italic">—</span>}
                            </td>
                          )}
                        </tr>
                      );
                    })}
                  </Fragment>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}

function fmtNum(n: number | null | undefined): string {
  if (n == null) return "—";
  return n.toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}

function fmtDiff(n: number): string {
  if (Math.abs(n) < 0.005) return "—";
  const s = Math.abs(n).toLocaleString("en-US", {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  });
  return n > 0 ? "+" + s : "-" + s;
}
