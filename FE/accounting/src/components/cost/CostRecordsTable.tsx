"use client";

import { type CSSProperties, useMemo } from "react";
import type { CostRecord } from "@/features/cost/schemas/cost-import-schema";

const TH =
  "overflow-hidden border-r border-b border-zinc-300 bg-zinc-100 px-3 py-2 text-left font-semibold text-ellipsis whitespace-nowrap";
const TH_CMS =
  "overflow-hidden border-r border-b border-amber-300 bg-amber-100 px-3 py-2 text-left font-semibold text-ellipsis whitespace-nowrap";
const TH_WS =
  "overflow-hidden border-r border-b border-emerald-300 bg-emerald-100 px-3 py-2 text-left font-semibold text-ellipsis whitespace-nowrap";
// Header cột chênh lệch: đỏ đậm chữ trắng — giống bảng "Chi tiết đối soát" bên doanh thu. Viền
// zinc-400 để đường kẻ vẫn hiện trên nền đỏ (không dùng border trùng màu nền).
const TH_DIFF =
  "overflow-hidden border-r border-b border-zinc-400 bg-red-500 px-3 py-2 text-left font-semibold text-white text-ellipsis whitespace-nowrap";
// Ô cột chênh lệch: nền đỏ nhạt + viền xám (zinc-200) để đồng bộ với các cột khác (zinc-100 quá
// nhạt nên bị nền đỏ che mờ).
const DIFF_CELL =
  "overflow-hidden border-r border-b border-zinc-200 bg-red-50 px-3 py-2 align-top text-zinc-700 text-ellipsis whitespace-nowrap";

function cellCls(bg: string): string {
  return (
    "overflow-hidden border-r border-b border-zinc-100 px-3 py-2 align-top text-zinc-700 text-ellipsis whitespace-nowrap " +
    bg
  );
}

/** Thiếu giá trị → "—" (giống bên đối soát doanh thu). */
function fmtNum(n: number | null | undefined): string {
  if (n == null) return "—";
  return n.toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}

function fmtText(s: string | null | undefined): string {
  return s == null || s === "" ? "—" : s;
}

/** ISO LocalDateTime ("2026-06-05T00:00:15") → "05/06/2026"; thiếu → "—". */
function fmtDate(s: string | null | undefined): string {
  if (s == null || s === "") return "—";
  const datePart = s.split("T")[0] ?? s;
  const [y, m, d] = datePart.split("-");
  return y && m && d ? `${d}/${m}/${y}` : datePart;
}

/** ~0 → xám; lệch (≠0) → đỏ đậm (dung sai 0, đồng bộ đối soát doanh thu). */
function diffCls(n: number | null | undefined): string {
  if (n == null) return "";
  return Math.abs(n) < 0.005 ? "text-zinc-500" : "text-red-600 font-semibold";
}

/** Nhãn tiếng Việt + màu badge cho enum trạng thái (BE lưu tiếng Anh trong recon_status). */
const STATUS_META: Record<CostRecord["reconStatus"], { label: string; cls: string }> = {
  MATCHED: { label: "Khớp", cls: "bg-emerald-100 text-emerald-700" },
  MISMATCH: { label: "Lệch", cls: "bg-red-100 text-red-700 font-semibold" },
  NO_INFO: { label: "Không có thông tin", cls: "bg-zinc-100 text-zinc-500" },
};

function StatusBadge({ status }: { status: CostRecord["reconStatus"] }) {
  const meta = STATUS_META[status];
  return (
    <span className={"inline-block rounded px-2 py-0.5 text-xs " + meta.cls}>{meta.label}</span>
  );
}

// Ước lượng width cột theo nội dung: font mono ở text-xs ≈ CHAR_PX/ký tự, cộng padding px-3 + viền.
const CHAR_PX = 7.3;
// Đệm rộng hơn để header (in đậm, không phải mono) không bị cắt ở cột ngắn như PACKAGE_ID.
const CELL_PAD = 40;
const MIN_KEY_W = 90;
const MAX_KEY_W = 420;

/** Width vừa đủ để hiển thị hết nội dung dài nhất (và tiêu đề) của 1 cột khóa, kẹp [min, max]. */
function fitWidth(
  header: string,
  items: readonly CostRecord[],
  get: (r: CostRecord) => string | null | undefined,
): number {
  let longest = header.length;
  for (const r of items) {
    const len = (get(r) ?? "").length;
    if (len > longest) longest = len;
  }
  return Math.min(MAX_KEY_W, Math.max(MIN_KEY_W, Math.round(longest * CHAR_PX + CELL_PAD)));
}

// Width cố định (px) cho các cột không ghim. Các cột ghim (order/package/burger/sup) tính động.
const W_FIXED = {
  paymentDate: 110,
  partner: 150,
  supCost: 130,
  pkgBaseCms: 150,
  baseCost: 120,
  baseDiff: 130,
  supShippingFee: 215,
  pkgShipCms: 150,
  shippingFee: 160,
  shipDiff: 130,
  pkgLabelCms: 150,
  labelFee: 130,
  labelDiff: 130,
  pkgTaxCms: 150,
  taxCost: 120,
  taxDiff: 130,
  totalCms: 150,
  totalAmount: 150,
  totalDiff: 140,
  invoiceNo: 150,
  status: 160,
} as const;

function headSticky(left: number): CSSProperties {
  return { position: "sticky", top: 0, left, zIndex: 40 };
}

function bodySticky(left: number): CSSProperties {
  return { position: "sticky", left, zIndex: 20 };
}

const stickyHeadStyle: CSSProperties = { position: "sticky", top: 0, zIndex: 30 };
const STICKY_EDGE = " border-r-2 border-r-zinc-300";

/** Nền so le THEO PACKAGE (chung package = chung màu), giống nhóm order bên đối soát doanh thu. */
function packageBg(colorIdx: number): string {
  return colorIdx % 2 === 0 ? "bg-white" : "bg-sky-50";
}

/**
 * Bảng đối soát giá vốn THEO PACKAGE. Cột per-item (SUP_COST/SUP_SHIPPING mỗi dòng); các cột tổng
 * theo package (tổng CMS base/ship/tổng, số xưởng, chênh lệch, trạng thái) CHỈ hiện ở DÒNG ĐẦU mỗi
 * package (các dòng sau để trống, nhìn như gộp ô). Chung package tô chung 1 màu (so le giữa các
 * package). 5 cột trái ghim cứng; width order/package/burger/sup tính động theo nội dung.
 */
export function CostRecordsTable({ items }: { items: readonly CostRecord[] }) {
  // Width động của 4 cột khóa — nguồn duy nhất cho <colgroup> lẫn offset ghim (khớp tuyệt đối).
  const keyW = useMemo(
    () => ({
      orderId: fitWidth("S_ORDER_ID", items, (r) => r.orderId),
      packageId: fitWidth("PACKAGE_ID", items, (r) => r.packageId),
      burgerSku: fitWidth("BURGER_SKU", items, (r) => r.burgerSku),
      supSku: fitWidth("SUP_SKU", items, (r) => r.supSku),
    }),
    [items],
  );

  // firstOfPackage (hiện tổng ở dòng đầu) + colorIdx (tô màu so le theo package). Item cùng package
  // nằm liền nhau do BE sort theo order/package.
  const pkgMeta = useMemo(() => {
    const out: { first: boolean; colorIdx: number }[] = [];
    let colorIdx = -1;
    let prevKey: string | null = null;
    for (const r of items) {
      const key = `${r.orderId ?? ""}|${r.packageId ?? ""}`;
      const first = key !== prevKey;
      if (first) colorIdx += 1;
      out.push({ first, colorIdx });
      prevKey = key;
    }
    return out;
  }, [items]);

  // Offset ghim = width cộng dồn của các cột trái đứng trước.
  const lOrder = W_FIXED.paymentDate;
  const lPackage = lOrder + keyW.orderId;
  const lBurger = lPackage + keyW.packageId;
  const lSup = lBurger + keyW.burgerSku;

  const totalWidth =
    W_FIXED.paymentDate +
    keyW.orderId +
    keyW.packageId +
    keyW.burgerSku +
    keyW.supSku +
    W_FIXED.partner +
    W_FIXED.supCost +
    W_FIXED.pkgBaseCms +
    W_FIXED.baseCost +
    W_FIXED.baseDiff +
    W_FIXED.supShippingFee +
    W_FIXED.pkgShipCms +
    W_FIXED.shippingFee +
    W_FIXED.shipDiff +
    W_FIXED.pkgLabelCms +
    W_FIXED.labelFee +
    W_FIXED.labelDiff +
    W_FIXED.pkgTaxCms +
    W_FIXED.taxCost +
    W_FIXED.taxDiff +
    W_FIXED.totalCms +
    W_FIXED.totalAmount +
    W_FIXED.totalDiff +
    W_FIXED.invoiceNo +
    W_FIXED.status;

  return (
    <div className="max-h-[70vh] overflow-auto rounded-md border border-zinc-200">
      <table
        className="border-separate border-spacing-0 text-xs"
        style={{ tableLayout: "fixed", width: totalWidth }}
      >
        <colgroup>
          <col style={{ width: W_FIXED.paymentDate }} />
          <col style={{ width: keyW.orderId }} />
          <col style={{ width: keyW.packageId }} />
          <col style={{ width: keyW.burgerSku }} />
          <col style={{ width: keyW.supSku }} />
          <col style={{ width: W_FIXED.partner }} />
          <col style={{ width: W_FIXED.supCost }} />
          <col style={{ width: W_FIXED.pkgBaseCms }} />
          <col style={{ width: W_FIXED.baseCost }} />
          <col style={{ width: W_FIXED.baseDiff }} />
          <col style={{ width: W_FIXED.supShippingFee }} />
          <col style={{ width: W_FIXED.pkgShipCms }} />
          <col style={{ width: W_FIXED.shippingFee }} />
          <col style={{ width: W_FIXED.shipDiff }} />
          <col style={{ width: W_FIXED.pkgLabelCms }} />
          <col style={{ width: W_FIXED.labelFee }} />
          <col style={{ width: W_FIXED.labelDiff }} />
          <col style={{ width: W_FIXED.pkgTaxCms }} />
          <col style={{ width: W_FIXED.taxCost }} />
          <col style={{ width: W_FIXED.taxDiff }} />
          <col style={{ width: W_FIXED.totalCms }} />
          <col style={{ width: W_FIXED.totalAmount }} />
          <col style={{ width: W_FIXED.totalDiff }} />
          <col style={{ width: W_FIXED.invoiceNo }} />
          <col style={{ width: W_FIXED.status }} />
        </colgroup>
        <thead>
          <tr style={{ height: 36 }}>
            <th style={headSticky(0)} className={TH}>
              Payment date
            </th>
            <th style={headSticky(lOrder)} className={TH}>
              S_ORDER_ID
            </th>
            <th style={headSticky(lPackage)} className={TH}>
              PACKAGE_ID
            </th>
            <th style={headSticky(lBurger)} className={TH}>
              BURGER_SKU
            </th>
            <th style={headSticky(lSup)} className={TH + STICKY_EDGE}>
              SUP_SKU
            </th>
            <th style={stickyHeadStyle} className={TH}>
              Partner
            </th>
            <th style={stickyHeadStyle} className={TH_CMS}>
              SUP_COST (CMS)
            </th>
            <th style={stickyHeadStyle} className={TH_CMS}>
              Tổng base/pkg (CMS)
            </th>
            <th style={stickyHeadStyle} className={TH_WS}>
              Base xưởng
            </th>
            <th style={stickyHeadStyle} className={TH_DIFF}>
              Chênh lệch base
            </th>
            <th style={stickyHeadStyle} className={TH_CMS}>
              SUP_SHIPPING_FEE (CMS)
            </th>
            <th style={stickyHeadStyle} className={TH_CMS}>
              Tổng ship/pkg (CMS)
            </th>
            <th style={stickyHeadStyle} className={TH_WS}>
              Shipping fee xưởng
            </th>
            <th style={stickyHeadStyle} className={TH_DIFF}>
              Chênh lệch ship
            </th>
            <th style={stickyHeadStyle} className={TH_CMS}>
              Tổng label/pkg (CMS)
            </th>
            <th style={stickyHeadStyle} className={TH_WS}>
              Label xưởng
            </th>
            <th style={stickyHeadStyle} className={TH_DIFF}>
              Chênh lệch label
            </th>
            <th style={stickyHeadStyle} className={TH_CMS}>
              Tổng tax/pkg (CMS)
            </th>
            <th style={stickyHeadStyle} className={TH_WS}>
              Tax xưởng
            </th>
            <th style={stickyHeadStyle} className={TH_DIFF}>
              Chênh lệch tax
            </th>
            <th style={stickyHeadStyle} className={TH_CMS}>
              Tổng package (CMS)
            </th>
            <th style={stickyHeadStyle} className={TH_WS}>
              Tổng theo xưởng
            </th>
            <th style={stickyHeadStyle} className={TH_DIFF}>
              Chênh lệch tổng
            </th>
            <th style={stickyHeadStyle} className={TH}>
              Invoice no.
            </th>
            <th style={stickyHeadStyle} className={TH}>
              Trạng thái
            </th>
          </tr>
        </thead>
        <tbody>
          {items.map((r, idx) => {
            const meta = pkgMeta[idx] ?? { first: true, colorIdx: idx };
            const first = meta.first;
            const bg = packageBg(meta.colorIdx);
            // Cột ghim cần nền đục để che nội dung cuộn phía dưới.
            const solidBg = bg;
            return (
              <tr
                key={`${r.orderId}|${r.packageId}|${r.burgerSku}|${r.supSku}|${r.shippingSeq}|${idx}`}
                className="hover:bg-zinc-50/40"
              >
                <td style={bodySticky(0)} className={cellCls(solidBg)}>
                  {fmtDate(r.paymentDate)}
                </td>
                <td
                  style={bodySticky(lOrder)}
                  className={cellCls(solidBg) + " font-mono"}
                  title={r.orderId ?? undefined}
                >
                  {fmtText(r.orderId)}
                </td>
                <td
                  style={bodySticky(lPackage)}
                  className={cellCls(solidBg) + " font-mono"}
                  title={r.packageId ?? undefined}
                >
                  {fmtText(r.packageId)}
                </td>
                <td
                  style={bodySticky(lBurger)}
                  className={cellCls(solidBg) + " font-mono"}
                  title={r.burgerSku ?? undefined}
                >
                  {fmtText(r.burgerSku)}
                </td>
                <td
                  style={bodySticky(lSup)}
                  className={cellCls(solidBg) + " font-mono" + STICKY_EDGE}
                  title={r.supSku ?? undefined}
                >
                  {fmtText(r.supSku)}
                </td>
                {/* --- Cột theo PACKAGE: chỉ hiện ở dòng đầu package --- */}
                <td className={cellCls(bg)} title={r.partner ?? undefined}>
                  {first ? fmtText(r.partner) : ""}
                </td>
                {/* --- Base --- */}
                <td className={cellCls(bg) + " text-right"}>{fmtNum(r.supCost)}</td>
                <td className={cellCls(bg) + " text-right font-medium"}>
                  {first ? fmtNum(r.pkgBaseCms) : ""}
                </td>
                <td className={cellCls(bg) + " text-right"}>{first ? fmtNum(r.baseCost) : ""}</td>
                <td className={DIFF_CELL + " text-right " + (first ? diffCls(r.baseDiff) : "")}>
                  {first ? fmtNum(r.baseDiff) : ""}
                </td>
                {/* --- Ship --- */}
                <td className={cellCls(bg) + " text-right"}>{fmtNum(r.supShippingFee)}</td>
                <td className={cellCls(bg) + " text-right font-medium"}>
                  {first ? fmtNum(r.pkgShipCms) : ""}
                </td>
                <td className={cellCls(bg) + " text-right"}>
                  {first ? fmtNum(r.shippingFee) : ""}
                </td>
                <td className={DIFF_CELL + " text-right " + (first ? diffCls(r.shipDiff) : "")}>
                  {first ? fmtNum(r.shipDiff) : ""}
                </td>
                {/* --- Label --- */}
                <td className={cellCls(bg) + " text-right font-medium"}>
                  {first ? fmtNum(r.pkgLabelCms) : ""}
                </td>
                <td className={cellCls(bg) + " text-right"}>{first ? fmtNum(r.labelFee) : ""}</td>
                <td className={DIFF_CELL + " text-right " + (first ? diffCls(r.labelDiff) : "")}>
                  {first ? fmtNum(r.labelDiff) : ""}
                </td>
                {/* --- Tax --- */}
                <td className={cellCls(bg) + " text-right font-medium"}>
                  {first ? fmtNum(r.pkgTaxCms) : ""}
                </td>
                <td className={cellCls(bg) + " text-right"}>{first ? fmtNum(r.taxCost) : ""}</td>
                <td className={DIFF_CELL + " text-right " + (first ? diffCls(r.taxDiff) : "")}>
                  {first ? fmtNum(r.taxDiff) : ""}
                </td>
                {/* --- Tổng --- */}
                <td className={cellCls(bg) + " text-right font-medium"}>
                  {first ? fmtNum(r.totalCms) : ""}
                </td>
                <td className={cellCls(bg) + " text-right"}>
                  {first ? fmtNum(r.totalAmount) : ""}
                </td>
                <td className={DIFF_CELL + " text-right " + (first ? diffCls(r.totalDiff) : "")}>
                  {first ? fmtNum(r.totalDiff) : ""}
                </td>
                <td className={cellCls(bg)} title={r.invoiceNo ?? undefined}>
                  {first ? fmtText(r.invoiceNo) : ""}
                </td>
                <td className={cellCls(bg)}>
                  {first ? <StatusBadge status={r.reconStatus} /> : ""}
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}
