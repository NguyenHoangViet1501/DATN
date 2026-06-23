"use client";

import { useMemo } from "react";
import type { SellerSummary } from "@/features/revenue/schemas/reconciliation-schema";

const HEADER_TH =
  "border-r border-b border-zinc-300 bg-zinc-100 px-3 py-2 text-left font-semibold whitespace-nowrap";
const HEADER_TH_REPORT =
  "border-r border-b border-amber-300 bg-amber-100 px-3 py-2 text-left font-semibold whitespace-nowrap";
const HEADER_TH_CALC =
  "border-r border-b border-emerald-300 bg-emerald-100 px-3 py-2 text-left font-semibold whitespace-nowrap";

export function SellerSummaryTable({ items }: { items: readonly SellerSummary[] }) {
  const totals = useMemo(() => {
    let self = 0;
    let cms = 0;
    let actual = 0;
    for (const item of items) {
      self += item.buyerPaidSelf ?? 0;
      cms += item.sellerPaidSystem ?? 0;
      actual += item.buyerPaidActual ?? 0;
    }
    // CL có dấu (net): tổng = tổng thực tế − tổng tính (đơn payment lớn/nhỏ hơn lúc tính bù trừ nhau).
    return { self, cms, actual, clActualSelf: actual - self, clSelfCms: self - cms };
  }, [items]);

  const stickyHeadStyle = { position: "sticky", top: 0, zIndex: 30 } as const;
  const stickyTotalStyle = { position: "sticky", top: 36, zIndex: 20 } as const;

  return (
    <div className="max-h-[70vh] overflow-auto rounded-md border border-zinc-200">
      <table className="w-full border-separate border-spacing-0 text-xs">
        <thead>
          <tr style={{ height: 36 }}>
            <th style={stickyHeadStyle} className={HEADER_TH}>Mã seller</th>
            <th style={stickyHeadStyle} className={HEADER_TH}>Mail seller</th>
            <th style={stickyHeadStyle} className={HEADER_TH_CALC}>Tự tính</th>
            <th style={stickyHeadStyle} className={HEADER_TH_REPORT}>CMS</th>
            <th style={stickyHeadStyle} className={HEADER_TH_CALC}>Thực tế</th>
            <th style={stickyHeadStyle} className={HEADER_TH_CALC}>CL Thực tế - Tự tính</th>
            <th style={stickyHeadStyle} className={HEADER_TH_CALC}>CL Tự tính - CMS</th>
          </tr>
          {/* Dòng TỔNG CỘNG */}
          <tr className="bg-yellow-100 font-bold border-b border-zinc-300 text-zinc-900">
            <td style={stickyTotalStyle} className={cellCls("bg-yellow-100 font-bold text-zinc-900")}>TỔNG CỘNG</td>
            <td style={stickyTotalStyle} className={cellCls("bg-yellow-100 font-bold text-zinc-900")}>{""}</td>
            <td style={stickyTotalStyle} className={cellCls("bg-yellow-100 font-bold text-zinc-900")}>{fmtNum(totals.self)}</td>
            <td style={stickyTotalStyle} className={cellCls("bg-yellow-100 font-bold text-zinc-900")}>{fmtNum(totals.cms)}</td>
            <td style={stickyTotalStyle} className={cellCls("bg-yellow-100 font-bold text-zinc-900")}>{fmtNum(totals.actual)}</td>
            <td style={stickyTotalStyle} className={cellCls("bg-yellow-100 font-bold text-zinc-900 " + diffCls(totals.clActualSelf))}>
              {fmtDiff(totals.clActualSelf)}
            </td>
            <td style={stickyTotalStyle} className={cellCls("bg-yellow-100 font-bold text-zinc-900 " + diffCls(totals.clSelfCms))}>
              {fmtDiff(totals.clSelfCms)}
            </td>
          </tr>
        </thead>
        <tbody>

          {/* Dữ liệu từng Seller */}
          {items.map((s, idx) => {
            const bg = idx % 2 === 0 ? "bg-white" : "bg-zinc-50/50";
            const self = s.buyerPaidSelf ?? 0;
            const cms = s.sellerPaidSystem ?? 0;
            const actual = s.buyerPaidActual ?? 0;
            const clActualSelf = actual - self;
            const clSelfCms = self - cms;

            return (
              <tr key={s.sellerId ?? idx} className="hover:bg-zinc-50/70">
                <td className={cellCls(bg) + " font-mono"}>{s.sellerId ?? "—"}</td>
                <td className={cellCls(bg)}>{s.sellerEmail ?? "—"}</td>
                <td className={cellCls(bg)}>{fmtNum(self)}</td>
                <td className={cellCls(bg)}>{fmtNum(cms)}</td>
                <td className={cellCls(bg)}>{fmtNum(actual)}</td>
                <td className={cellCls(bg) + " " + diffCls(clActualSelf)}>{fmtDiff(clActualSelf)}</td>
                <td className={cellCls(bg) + " " + diffCls(clSelfCms)}>{fmtDiff(clSelfCms)}</td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}

function cellCls(bg: string): string {
  return "border-r border-b border-zinc-100 px-3 py-2 align-top text-zinc-700 whitespace-nowrap " + bg;
}

function fmtNum(n: number | null | undefined): string {
  if (n == null) return "—";
  return n.toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}

/** Hiển thị chênh lệch CÓ DẤU (+/−) để biết payment lớn hơn hay nhỏ hơn lúc tính; ~0 → "—". */
function fmtDiff(n: number): string {
  if (Math.abs(n) < 0.005) return "—";
  const s = Math.abs(n).toLocaleString("en-US", {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  });
  return n > 0 ? "+" + s : "-" + s;
}

/** ~0 → xám; có lệch (≠0) → đỏ (dung sai 0, đồng bộ tab chi tiết). */
function diffCls(n: number): string {
  return Math.abs(n) < 0.005 ? "text-zinc-500" : "text-red-600 font-semibold";
}
