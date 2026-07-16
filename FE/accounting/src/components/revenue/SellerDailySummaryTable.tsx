"use client";

import { useMemo, useState, Fragment } from "react";
import type { SellerDailySummary } from "@/features/revenue/schemas/reconciliation-schema";

interface SellerDailySummaryTableProps {
  items: readonly SellerDailySummary[];
}

export function SellerDailySummaryTable({ items }: SellerDailySummaryTableProps) {
  const [sellerSearch, setSellerSearch] = useState("");

  // 1. Lọc và sắp xếp các dòng dữ liệu phẳng theo Seller ID, sau đó theo Ngày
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

  // 2. Gom nhóm theo Seller ID để phục vụ việc merge ô (rowSpan) và tô màu so le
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

  // 3. Tính toán tổng cộng trên tập dữ liệu đã lọc
  const totals = useMemo(() => {
    let selfSum = 0;
    let diffSum = 0;
    for (const item of filteredAndSortedItems) {
      selfSum += item.buyerPaidSelf ?? 0;
      diffSum += item.diff ?? 0;
    }
    return { self: selfSum, diff: diffSum };
  }, [filteredAndSortedItems]);

  // Hỗ trợ hiển thị ngày dạng dd/MM/yyyy
  const formatDay = (isoDate: string) => {
    const parts = isoDate.split("-");
    return parts.length === 3 ? `${parts[2]}/${parts[1]}/${parts[0]}` : isoDate;
  };

  const stickyHeadStyle = { position: "sticky", top: 0, zIndex: 30 } as const;
  const stickyTotalStyle = { position: "sticky", top: 36, zIndex: 20 } as const;

  return (
    <div className="flex flex-col gap-3">
      {/* Thanh công cụ tìm kiếm */}
      <div className="flex items-center gap-3">
        <label className="flex items-center gap-2 text-xs font-medium text-zinc-600">
          Tìm Seller ID:
          <input
            type="search"
            value={sellerSearch}
            onChange={(e) => setSellerSearch(e.target.value)}
            placeholder="Nhập Seller ID..."
            className="rounded-md border border-zinc-300 px-2.5 py-1.5 text-xs text-zinc-800 w-48 focus:outline-none focus:border-brand-navy"
          />
        </label>
        <span className="text-xs text-zinc-500">
          Hiển thị: <strong>{filteredAndSortedItems.length}</strong> dòng dữ liệu (<strong>{sellerGroups.length}</strong> Sellers)
        </span>
      </div>

      {filteredAndSortedItems.length === 0 ? (
        <p className="text-sm text-zinc-500">Không có dữ liệu hiển thị.</p>
      ) : (
        <div className="max-h-[70vh] overflow-auto rounded-md border border-zinc-200">
          <table className="w-full border-separate border-spacing-0 text-xs table-fixed">
            <thead>
              {/* Tiêu đề cột chính: 5 cột (20% mỗi cột) */}
              <tr className="h-[36px] bg-zinc-200 text-zinc-800 font-bold">
                <th style={stickyHeadStyle} className="border-r border-b border-zinc-300 bg-zinc-200 px-3 py-2 text-left whitespace-nowrap w-[15%]">
                  Seller
                </th>
                <th style={stickyHeadStyle} className="border-r border-b border-zinc-300 bg-zinc-200 px-3 py-2 text-left whitespace-nowrap w-[15%]">
                  Ngày
                </th>
                <th style={stickyHeadStyle} className="border-r border-b border-zinc-300 bg-zinc-200 px-3 py-2 text-right whitespace-nowrap w-[20%]">
                  Tự tính
                </th>
                <th style={stickyHeadStyle} className="border-r border-b border-zinc-300 bg-zinc-200 px-3 py-2 text-right whitespace-nowrap w-[20%]">
                  Chênh lệch
                </th>
                <th style={stickyHeadStyle} className="border-r border-b border-zinc-300 bg-zinc-200 px-3 py-2 text-left whitespace-nowrap w-[30%]">
                  Ghi chú
                </th>
              </tr>

              {/* Hàng tổng cộng đặt ở đầu và được fix cứng */}
              <tr className="h-[36px] bg-yellow-100 text-zinc-900 font-bold border-b border-zinc-300">
                <th style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-yellow-100 px-3 py-2 text-left whitespace-nowrap">
                  TỔNG CỘNG
                </th>
                <th style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-yellow-100 px-3 py-2 text-left whitespace-nowrap">
                  Total
                </th>
                <th style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-yellow-100 px-3 py-2 text-right whitespace-nowrap text-emerald-800">
                  {fmtNum(totals.self)}
                </th>
                <th
                  style={stickyTotalStyle}
                  className={`border-r border-b border-zinc-300 bg-yellow-100 px-3 py-2 text-right whitespace-nowrap ${
                    Math.abs(totals.diff) >= 0.005 ? "text-red-600" : "text-zinc-500"
                  }`}
                >
                  {fmtDiff(totals.diff)}
                </th>
                <th style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-yellow-100 px-3 py-2 text-left whitespace-nowrap">
                </th>
              </tr>
            </thead>
            <tbody>
              {/* Dữ liệu các seller và ngày tương ứng */}
              {sellerGroups.map((group, groupIndex) => {
                const isEvenSeller = groupIndex % 2 === 0;
                const bgClass = isEvenSeller ? "bg-white" : "bg-zinc-50/70";

                return (
                  <Fragment key={group.sellerId}>
                    {group.items.map((item, itemIndex) => {
                      const formattedDayStr = formatDay(item.day);
                      const valSelf = item.buyerPaidSelf;
                      const valDiff = item.diff;
                      const isDiffNonZero = valDiff !== undefined && valDiff !== null && Math.abs(valDiff) >= 0.005;

                      return (
                        <tr key={`${item.day}-${itemIndex}`} className="hover:bg-zinc-100/50">
                          {/* Ô Seller: chỉ render ở dòng đầu tiên, merge toàn bộ dòng trong nhóm */}
                          {itemIndex === 0 && (
                            <td
                              rowSpan={group.items.length}
                              className={`border-r border-b border-zinc-200 px-3 py-2 font-mono text-zinc-700 font-bold align-middle text-left whitespace-nowrap ${bgClass}`}
                            >
                              {group.sellerId}
                            </td>
                          )}
                          <td className={`border-r border-b border-zinc-200 px-3 py-2 text-zinc-700 whitespace-nowrap ${bgClass}`}>
                            {formattedDayStr}
                          </td>
                          <td className={`border-r border-b border-zinc-200 px-3 py-2 text-right text-zinc-700 whitespace-nowrap ${bgClass}`}>
                            {valSelf !== undefined && valSelf !== null ? fmtNum(valSelf) : "—"}
                          </td>
                          <td
                            className={`border-r border-b border-zinc-200 px-3 py-2 text-right whitespace-nowrap ${bgClass} ${
                              isDiffNonZero ? "text-red-600 font-semibold" : "text-zinc-400"
                            }`}
                          >
                            {valDiff !== undefined && valDiff !== null ? (isDiffNonZero ? fmtDiff(valDiff) : "—") : "—"}
                          </td>
                          {/* Ô Note: chỉ render ở dòng đầu tiên, merge toàn bộ dòng trong nhóm */}
                          {itemIndex === 0 && (
                            <td
                              rowSpan={group.items.length}
                              className={`border-r border-b border-zinc-200 px-3 py-2 text-zinc-600 align-top text-left whitespace-pre-wrap break-words ${bgClass}`}
                            >
                              {group.note || <span className="text-zinc-300">—</span>}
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
