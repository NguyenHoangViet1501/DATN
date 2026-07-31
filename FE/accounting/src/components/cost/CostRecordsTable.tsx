"use client";

import { type CSSProperties, useEffect, useMemo, useRef, useState } from "react";
import type {
  CostRecord,
  CostRecordTotals,
} from "@/features/cost/schemas/cost-import-schema";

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

/** Ô ghi chú: cho text xuống dòng (không cắt ellipsis) để đọc/sửa ghi chú dài. */
function noteCellCls(bg: string): string {
  return "border-r border-b border-zinc-100 px-3 py-2 align-top text-zinc-700 whitespace-normal " + bg;
}

/** Thiếu giá trị → "—" (giống bên đối soát doanh thu). */
function fmtNum(n: number | null | undefined): string {
  if (n == null) return "—";
  return n.toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}

function fmtText(s: string | null | undefined): string {
  return s == null || s === "" ? "—" : s;
}

/** Số đếm (quantity/side/front/back/other sides): số nguyên, KHÔNG thêm 2 số thập phân như tiền. */
function fmtCount(n: number | null | undefined): string {
  return n == null ? "—" : n.toLocaleString("en-US", { maximumFractionDigits: 0 });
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
  // 5 cột số đếm lấy nguyên từ Sale report — chỉ xem, hẹp vừa đủ tiêu đề.
  quantity: 90,
  side: 70,
  front: 70,
  back: 70,
  otherSides: 100,
  country: 130,
  shippingMethod: 140,
  shippingPaidBy: 130,
  partner: 150,
  supCost: 130,
  pkgBaseCms: 150,
  baseCost: 120,
  baseDiff: 130,
  supShippingFee: 215,
  pkgShipCms: 150,
  shippingFee: 160,
  shipDiff: 130,
  supLabelCost: 200,
  pkgLabelCms: 150,
  labelFee: 130,
  labelDiff: 130,
  supTaxCost: 190,
  pkgTaxCms: 150,
  taxCost: 120,
  taxDiff: 130,
  totalCms: 150,
  totalAmount: 150,
  totalDiff: 140,
  invoiceNo: 150,
  status: 160,
  note: 260,
} as const;

function headSticky(left: number): CSSProperties {
  return { position: "sticky", top: 0, left, zIndex: 40 };
}

function totalSticky(left: number): CSSProperties {
  return { position: "sticky", top: 36, left, zIndex: 35 };
}

function bodySticky(left: number): CSSProperties {
  return { position: "sticky", left, zIndex: 20 };
}

const stickyHeadStyle: CSSProperties = { position: "sticky", top: 0, zIndex: 30 };
const stickyTotalStyle: CSSProperties = { position: "sticky", top: 36, zIndex: 30 };
const STICKY_EDGE = " border-r-2 border-r-slate-300";

/** Nền so le THEO PACKAGE (100% đục để không bị cuộn đè chữ). */
function packageBg(colorIdx: number): string {
  return colorIdx % 2 === 0 ? "bg-white" : "bg-sky-50";
}

/**
 * Bảng đối soát giá vốn THEO PACKAGE. Cột per-item (SUP_COST/SUP_SHIPPING mỗi dòng); các cột tổng
 * theo package (tổng CMS base/ship/tổng, số xưởng, chênh lệch, trạng thái) CHỈ hiện ở DÒNG ĐẦU mỗi
 * package (các dòng sau để trống, nhìn như gộp ô). Chung package tô chung 1 màu (so le giữa các
 * package). 5 cột trái ghim cứng; width order/package/burger/sup tính động theo nội dung.
 */
/** Width vừa đủ để hiển thị 1 hoặc 2 dòng cho SKU (font nhỏ, cho phép xuống 2 dòng). */
function fitWidthSku(
  header: string,
  items: readonly CostRecord[],
  get: (r: CostRecord) => string | null | undefined,
): number {
  let longest = header.length;
  for (const r of items) {
    const len = (get(r) ?? "").length;
    const effectiveLen = len > 16 ? Math.ceil(len / 2) + 2 : len;
    if (effectiveLen > longest) longest = effectiveLen;
  }
  return Math.min(220, Math.max(110, Math.round(longest * 6.5 + 32)));
}

export function CostRecordsTable({
  items,
  totals,
  onSaveNote,
}: {
  items: readonly CostRecord[];
  /**
   * Hàng TỔNG do BE tính trên TOÀN BỘ dòng khớp bộ lọc. KHÔNG tự cộng từ {@link items} — items chỉ là
   * 1 trang nên cộng ở FE sẽ ra tổng của trang, không phải tổng cả kỳ.
   */
  totals: CostRecordTotals;
  /** Lưu ghi chú cho 1 package (gọi khi nội dung đổi). */
  onSaveNote: (orderId: string, packageId: string, note: string) => void;
}) {
  // Width động của 4 cột khóa — nguồn duy nhất cho <colgroup> lẫn offset ghim (khớp tuyệt đối).
  const keyW = useMemo(
    () => ({
      orderId: fitWidth("S_ORDER_ID", items, (r) => r.orderId),
      packageId: fitWidth("PACKAGE_ID", items, (r) => r.packageId),
      burgerSku: fitWidthSku("BURGER_SKU", items, (r) => r.burgerSku),
      supSku: fitWidthSku("SUP_SKU", items, (r) => r.supSku),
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

  // Hàng TỔNG lấy từ prop `totals` (BE tính theo TOÀN BỘ bộ lọc) — trước đây cộng tại FE từ `items`
  // nên chỉ ra tổng của TRANG đang xem.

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
    W_FIXED.quantity +
    W_FIXED.side +
    W_FIXED.front +
    W_FIXED.back +
    W_FIXED.otherSides +
    W_FIXED.country +
    W_FIXED.shippingMethod +
    W_FIXED.shippingPaidBy +
    W_FIXED.partner +
    W_FIXED.supCost +
    W_FIXED.pkgBaseCms +
    W_FIXED.baseCost +
    W_FIXED.baseDiff +
    W_FIXED.supShippingFee +
    W_FIXED.pkgShipCms +
    W_FIXED.shippingFee +
    W_FIXED.shipDiff +
    W_FIXED.supLabelCost +
    W_FIXED.pkgLabelCms +
    W_FIXED.labelFee +
    W_FIXED.labelDiff +
    W_FIXED.supTaxCost +
    W_FIXED.pkgTaxCms +
    W_FIXED.taxCost +
    W_FIXED.taxDiff +
    W_FIXED.totalCms +
    W_FIXED.totalAmount +
    W_FIXED.totalDiff +
    W_FIXED.invoiceNo +
    W_FIXED.status +
    W_FIXED.note;

  return (
    <div className="max-h-[72vh] overflow-auto rounded-xl border border-zinc-200/80 bg-white shadow-xs">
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
          <col style={{ width: W_FIXED.quantity }} />
          <col style={{ width: W_FIXED.side }} />
          <col style={{ width: W_FIXED.front }} />
          <col style={{ width: W_FIXED.back }} />
          <col style={{ width: W_FIXED.otherSides }} />
          <col style={{ width: W_FIXED.country }} />
          <col style={{ width: W_FIXED.shippingMethod }} />
          <col style={{ width: W_FIXED.shippingPaidBy }} />
          <col style={{ width: W_FIXED.partner }} />
          <col style={{ width: W_FIXED.supCost }} />
          <col style={{ width: W_FIXED.pkgBaseCms }} />
          <col style={{ width: W_FIXED.baseCost }} />
          <col style={{ width: W_FIXED.baseDiff }} />
          <col style={{ width: W_FIXED.supShippingFee }} />
          <col style={{ width: W_FIXED.pkgShipCms }} />
          <col style={{ width: W_FIXED.shippingFee }} />
          <col style={{ width: W_FIXED.shipDiff }} />
          <col style={{ width: W_FIXED.supLabelCost }} />
          <col style={{ width: W_FIXED.pkgLabelCms }} />
          <col style={{ width: W_FIXED.labelFee }} />
          <col style={{ width: W_FIXED.labelDiff }} />
          <col style={{ width: W_FIXED.supTaxCost }} />
          <col style={{ width: W_FIXED.pkgTaxCms }} />
          <col style={{ width: W_FIXED.taxCost }} />
          <col style={{ width: W_FIXED.taxDiff }} />
          <col style={{ width: W_FIXED.totalCms }} />
          <col style={{ width: W_FIXED.totalAmount }} />
          <col style={{ width: W_FIXED.totalDiff }} />
          <col style={{ width: W_FIXED.invoiceNo }} />
          <col style={{ width: W_FIXED.status }} />
          <col style={{ width: W_FIXED.note }} />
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
              Quantity
            </th>
            <th style={stickyHeadStyle} className={TH}>
              Side
            </th>
            <th style={stickyHeadStyle} className={TH}>
              Front
            </th>
            <th style={stickyHeadStyle} className={TH}>
              Back
            </th>
            <th style={stickyHeadStyle} className={TH}>
              Other sides
            </th>
            <th style={stickyHeadStyle} className={TH}>
              Country
            </th>
            <th style={stickyHeadStyle} className={TH}>
              Shipping method
            </th>
            <th style={stickyHeadStyle} className={TH}>
              Ship trả bởi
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
              SUP_LABEL_COST (CMS)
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
              SUP_TAX_COST (CMS)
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
            <th style={stickyHeadStyle} className={TH}>
              Ghi chú
            </th>
          </tr>

          {/* Hàng TỔNG CỘNG Sticky (Top Row 2) */}
          <tr className="bg-amber-100 font-bold border-b border-zinc-300 text-slate-900" style={{ height: 36 }}>
            <td style={totalSticky(0)} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 font-bold text-center">
              TỔNG
            </td>
            <td style={totalSticky(lOrder)} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"></td>
            <td style={totalSticky(lPackage)} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"></td>
            <td style={totalSticky(lBurger)} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"></td>
            <td style={totalSticky(lSup)} className={"border-r border-b border-zinc-300 bg-amber-100 px-3 py-2" + STICKY_EDGE}></td>
            {/* 9 ô rỗng: Quantity · Side · Front · Back · Other sides (số đếm, KHÔNG cộng tổng vì
                không tham gia đối soát) rồi Country · Shipping method · Ship trả bởi · Partner (cột
                chữ). Thêm/bớt cột ở header PHẢI sửa số ô rỗng ở đây, nếu không dòng tổng lệch cột. */}
            <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"></td>
            <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"></td>
            <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"></td>
            <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"></td>
            <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"></td>
            <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"></td>
            <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"></td>
            <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"></td>
            <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"></td>
            <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold">
              {fmtNum(totals.supCost)}
            </td>
            <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold">
              {fmtNum(totals.pkgBaseCms)}
            </td>
            <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold">
              {fmtNum(totals.baseCost)}
            </td>
            <td style={stickyTotalStyle} className={"border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold " + diffCls(totals.baseDiff)}>
              {fmtNum(totals.baseDiff)}
            </td>
            <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold">
              {fmtNum(totals.supShippingFee)}
            </td>
            <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold">
              {fmtNum(totals.pkgShipCms)}
            </td>
            <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold">
              {fmtNum(totals.shippingFee)}
            </td>
            <td style={stickyTotalStyle} className={"border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold " + diffCls(totals.shipDiff)}>
              {fmtNum(totals.shipDiff)}
            </td>
            <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold">
              {fmtNum(totals.supLabelCost)}
            </td>
            <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold">
              {fmtNum(totals.pkgLabelCms)}
            </td>
            <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold">
              {fmtNum(totals.labelFee)}
            </td>
            <td style={stickyTotalStyle} className={"border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold " + diffCls(totals.labelDiff)}>
              {fmtNum(totals.labelDiff)}
            </td>
            <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold">
              {fmtNum(totals.supTaxCost)}
            </td>
            <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold">
              {fmtNum(totals.pkgTaxCms)}
            </td>
            <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold">
              {fmtNum(totals.taxCost)}
            </td>
            <td style={stickyTotalStyle} className={"border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold " + diffCls(totals.taxDiff)}>
              {fmtNum(totals.taxDiff)}
            </td>
            <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold">
              {fmtNum(totals.totalCms)}
            </td>
            <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold">
              {fmtNum(totals.totalAmount)}
            </td>
            <td style={stickyTotalStyle} className={"border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold " + diffCls(totals.totalDiff)}>
              {fmtNum(totals.totalDiff)}
            </td>
            <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"></td>
            <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"></td>
            <td style={stickyTotalStyle} className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"></td>
          </tr>
        </thead>
        <tbody>
          {items.map((r, idx) => {
            const meta = pkgMeta[idx] ?? { first: true, colorIdx: idx };
            const first = meta.first;
            const bg = packageBg(meta.colorIdx);
            // Cột ghim dùng màu nền 100% đục (opaque) để không bị cuộn đè chữ.
            const solidBg = bg;
            return (
              <tr
                key={`${r.orderId}|${r.packageId}|${r.burgerSku}|${r.supSku}|${r.shippingSeq}|${idx}`}
                className="hover:bg-amber-50/50 transition-colors"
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
                  className={
                    "overflow-hidden border-r border-b border-zinc-100 px-2 py-1.5 align-top text-zinc-700 font-mono " +
                    solidBg
                  }
                  title={r.burgerSku ?? undefined}
                >
                  <div className="text-[11px] leading-tight whitespace-normal break-all line-clamp-2">
                    {fmtText(r.burgerSku)}
                  </div>
                </td>
                <td
                  style={bodySticky(lSup)}
                  className={
                    "overflow-hidden border-r border-b border-zinc-100 px-2 py-1.5 align-top text-zinc-700 font-mono " +
                    solidBg +
                    STICKY_EDGE
                  }
                  title={r.supSku ?? undefined}
                >
                  <div className="text-[11px] leading-tight whitespace-normal break-all line-clamp-2">
                    {fmtText(r.supSku)}
                  </div>
                </td>
                {/* Số đếm của TỪNG LINE-ITEM (lấy nguyên từ report) → hiện ở mọi dòng, không gộp
                    theo package như các cột bên phải. */}
                <td className={cellCls(bg) + " text-right"}>{fmtCount(r.quantity)}</td>
                <td className={cellCls(bg) + " text-right"}>{fmtCount(r.side)}</td>
                <td className={cellCls(bg) + " text-right"}>{fmtCount(r.front)}</td>
                <td className={cellCls(bg) + " text-right"}>{fmtCount(r.back)}</td>
                <td className={cellCls(bg) + " text-right"}>{fmtCount(r.otherSides)}</td>
                {/* --- Cột theo PACKAGE: chỉ hiện ở dòng đầu package --- */}
                <td className={cellCls(bg)} title={r.country ?? undefined}>
                  {first ? fmtText(r.country) : ""}
                </td>
                <td className={cellCls(bg)} title={r.shippingMethod ?? undefined}>
                  {first ? fmtText(r.shippingMethod) : ""}
                </td>
                {/* Hiện TỪNG DÒNG (khác các cột package cạnh nó): phí ship chỉ đối soát khi partner
                    trả ship, nên nếu 1 package lẫn nhiều bên trả thì phải thấy được ngay ở đây. */}
                <td className={cellCls(bg)} title={r.shippingPaidBy ?? undefined}>
                  {fmtText(r.shippingPaidBy)}
                </td>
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
                <td className={cellCls(bg) + " text-right"}>{fmtNum(r.supLabelCost)}</td>
                <td className={cellCls(bg) + " text-right font-medium"}>
                  {first ? fmtNum(r.pkgLabelCms) : ""}
                </td>
                <td className={cellCls(bg) + " text-right"}>{first ? fmtNum(r.labelFee) : ""}</td>
                <td className={DIFF_CELL + " text-right " + (first ? diffCls(r.labelDiff) : "")}>
                  {first ? fmtNum(r.labelDiff) : ""}
                </td>
                {/* --- Tax --- */}
                <td className={cellCls(bg) + " text-right"}>{fmtNum(r.supTaxCost)}</td>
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
                <td className={noteCellCls(bg)}>
                  {first ? (
                    <NoteCell
                      orderId={r.orderId}
                      packageId={r.packageId}
                      note={r.note ?? ""}
                      onSave={onSaveNote}
                    />
                  ) : (
                    ""
                  )}
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}

/**
 * Ô ghi chú theo package có 2 chế độ (giống bảng báo cáo seller bên doanh thu):
 * - Xem: hiện text (tự xuống dòng) + nút bút chì để sửa.
 * - Sửa: textarea tự co chiều cao, kèm nút ✓ (lưu, Ctrl+Enter) và ✕ (huỷ, Esc).
 *
 * Chỉ gọi onSave khi nội dung đổi so với gốc. Dòng không có orderId thì không cho sửa.
 */
function NoteCell({
  orderId,
  packageId,
  note,
  onSave,
}: {
  orderId: string | null;
  packageId: string | null;
  note: string;
  onSave: (orderId: string, packageId: string, note: string) => void;
}) {
  const [editing, setEditing] = useState(false);
  const [draft, setDraft] = useState(note);
  const textareaRef = useRef<HTMLTextAreaElement>(null);

  useEffect(() => {
    const el = textareaRef.current;
    if (editing && el) {
      el.style.height = "auto";
      el.style.height = `${el.scrollHeight}px`;
      el.focus();
      el.setSelectionRange(el.value.length, el.value.length);
    }
  }, [editing, draft]);

  if (orderId == null) {
    return <span className="text-zinc-400">—</span>;
  }

  const startEdit = () => {
    setDraft(note);
    setEditing(true);
  };

  const cancel = () => {
    setDraft(note);
    setEditing(false);
  };

  const save = () => {
    const trimmed = draft.trim();
    if (trimmed !== note.trim()) {
      onSave(orderId, packageId ?? "", trimmed);
    }
    setEditing(false);
  };

  if (editing) {
    return (
      <div className="flex w-full items-start gap-1">
        <textarea
          ref={textareaRef}
          value={draft}
          maxLength={2000}
          rows={1}
          placeholder="Nhập ghi chú…"
          aria-label={`Ghi chú cho package ${packageId ?? orderId}`}
          onChange={(e) => setDraft(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === "Escape") {
              cancel();
            } else if (e.key === "Enter" && (e.ctrlKey || e.metaKey)) {
              save();
            }
          }}
          className="min-h-[2rem] min-w-0 flex-1 resize-none overflow-hidden break-words rounded border border-brand-navy bg-white px-1.5 py-1 leading-snug text-zinc-700 focus:outline-none"
        />
        <button
          type="button"
          onClick={save}
          title="Lưu (Ctrl+Enter)"
          aria-label="Lưu ghi chú"
          className="shrink-0 rounded p-1 text-emerald-600 hover:bg-emerald-50"
        >
          <CheckIcon />
        </button>
        <button
          type="button"
          onClick={cancel}
          title="Huỷ (Esc)"
          aria-label="Huỷ sửa ghi chú"
          className="shrink-0 rounded p-1 text-red-500 hover:bg-red-50"
        >
          <CloseIcon />
        </button>
      </div>
    );
  }

  return (
    <div className="group flex w-full items-start gap-1">
      <span className="min-w-0 flex-1 whitespace-pre-wrap [overflow-wrap:anywhere] leading-snug">
        {note ? note : <span className="text-zinc-400">Thêm ghi chú…</span>}
      </span>
      <button
        type="button"
        onClick={startEdit}
        title="Sửa ghi chú"
        aria-label={`Sửa ghi chú cho package ${packageId ?? orderId}`}
        className="shrink-0 rounded p-1 text-zinc-400 opacity-0 transition-opacity hover:bg-zinc-100 hover:text-zinc-600 focus:opacity-100 group-hover:opacity-100"
      >
        <PencilIcon />
      </button>
    </div>
  );
}

function PencilIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M12 20h9" />
      <path d="M16.5 3.5a2.121 2.121 0 0 1 3 3L7 19l-4 1 1-4Z" />
    </svg>
  );
}

function CheckIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M20 6 9 17l-5-5" />
    </svg>
  );
}

function CloseIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M18 6 6 18M6 6l12 12" />
    </svg>
  );
}
