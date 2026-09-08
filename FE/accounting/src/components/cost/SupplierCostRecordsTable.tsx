"use client";

import { Check, Pencil, X } from "lucide-react";
import { ClFilterDropdown } from "@/components/revenue/CheckDetailTable";
import { type CSSProperties, useEffect, useMemo, useRef, useState } from "react";
import { useSaveSupplierCostNote } from "@/features/supplier-cost/hooks/use-supplier-cost";
import type {
  SupplierCostRecord,
  SupplierCostTotals,
  SupplierReconStatus,
} from "@/features/supplier-cost/schemas/supplier-cost-schema";

// ----- Class ô: cùng hệ với bảng "Chi tiết đối soát" của giá vốn cũ -----
const TH =
  "overflow-hidden border-r border-b border-zinc-300 bg-zinc-100 px-3 py-2 text-left font-semibold text-ellipsis whitespace-nowrap";
/** Số HỆ THỐNG TỰ TÍNH (thay chỗ của cột CMS bên bảng cũ). */
const TH_SELF =
  "overflow-hidden border-r border-b border-amber-300 bg-amber-100 px-3 py-2 text-left font-semibold text-ellipsis whitespace-nowrap";
const TH_WS =
  "overflow-hidden border-r border-b border-emerald-300 bg-emerald-100 px-3 py-2 text-left font-semibold text-ellipsis whitespace-nowrap";
const TH_DIFF =
  "overflow-hidden border-r border-b border-zinc-400 bg-red-500 px-3 py-2 text-left font-semibold text-white text-ellipsis whitespace-nowrap";
const DIFF_CELL =
  "overflow-hidden border-r border-b border-zinc-200 bg-red-50 px-3 py-2 align-top text-zinc-700 text-ellipsis whitespace-nowrap";

function cellCls(bg: string): string {
  return (
    "overflow-hidden border-r border-b border-zinc-100 px-3 py-2 align-top text-zinc-700 text-ellipsis whitespace-nowrap " +
    bg
  );
}

/** Ô ghi chú: cho xuống dòng (không cắt ellipsis) để đọc/sửa ghi chú dài. */
function noteCellCls(bg: string): string {
  return (
    "border-r border-b border-zinc-100 px-2 py-1.5 align-top text-zinc-700 whitespace-normal " + bg
  );
}

function fmtNum(n: number | null | undefined): string {
  if (n == null) {
    return "—";
  }
  return n.toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}

function fmtText(s: string | null | undefined): string {
  return s == null || s === "" ? "—" : s;
}

function fmtCount(n: number | null | undefined): string {
  return n == null ? "—" : n.toLocaleString("en-US", { maximumFractionDigits: 0 });
}

/** ISO LocalDateTime → "dd/MM/yyyy"; thiếu → "—". */
function fmtDate(s: string | null | undefined): string {
  if (s == null || s === "") {
    return "—";
  }
  const datePart = s.split("T")[0] ?? s;
  const [y, m, d] = datePart.split("-");
  return y && m && d ? `${d}/${m}/${y}` : datePart;
}

const STATUS_BADGE: Record<SupplierReconStatus, { label: string; cls: string }> = {
  MATCHED: { label: "Khớp", cls: "bg-emerald-50 text-emerald-700 border border-emerald-200" },
  MISMATCH: { label: "Lệch", cls: "bg-red-50 text-red-700 border border-red-200" },
  NO_INFO: { label: "Chưa có TT", cls: "bg-zinc-100 text-zinc-600 border border-zinc-200" },
  MISSING_PRICE: { label: "Thiếu giá", cls: "bg-amber-50 text-amber-800 border border-amber-200" },
};

// Ước lượng width cột khoá theo nội dung — cùng công thức với bảng giá vốn cũ.
const CHAR_PX = 7.3;
const CELL_PAD = 40;
const MIN_KEY_W = 90;
const MAX_KEY_W = 420;

function fitWidth(
  header: string,
  items: readonly SupplierCostRecord[],
  get: (r: SupplierCostRecord) => string | null | undefined,
): number {
  let longest = header.length;
  for (const r of items) {
    const len = (get(r) ?? "").length;
    if (len > longest) {
      longest = len;
    }
  }
  return Math.min(MAX_KEY_W, Math.max(MIN_KEY_W, Math.round(longest * CHAR_PX + CELL_PAD)));
}

/** Width vừa đủ hiển thị 1–2 dòng cho SKU (font nhỏ) — cùng công thức bảng Import report. */
function fitWidthSku(
  header: string,
  items: readonly SupplierCostRecord[],
  get: (r: SupplierCostRecord) => string | null | undefined,
): number {
  let longest = header.length;
  for (const r of items) {
    const len = (get(r) ?? "").length;
    const effectiveLen = len > 16 ? Math.ceil(len / 2) + 2 : len;
    if (effectiveLen > longest) {
      longest = effectiveLen;
    }
  }
  return Math.min(220, Math.max(110, Math.round(longest * 6.5 + 32)));
}

/**
 * Width cố định (px) — ĐÚNG bộ cột của bảng "Chi tiết đối soát" bên Import report, chỉ bỏ cột
 * "Ship trả bởi" (giá vốn tự tính không dùng cột này). 4 cột khoá tính động theo nội dung.
 */
const W_FIXED = {
  /** Cột tích chọn package (chỉ hiện khi lọc đơn lệch). */
  check: 44,
  // Rộng hơn cột ngày thường vì header còn chứa nút lọc (giống cột "Chênh lệch tổng").
  paymentDate: 120,
  acceptedDate: 110,
  state: 130,
  quantity: 90,
  side: 70,
  front: 70,
  back: 70,
  otherSides: 100,
  country: 130,
  shippingMethod: 140,
  partner: 150,
  selfBase: 130,
  pkgSelfBase: 150,
  baseCost: 120,
  baseDiff: 130,
  selfShip: 215,
  pkgSelfShip: 150,
  shippingFee: 160,
  shipDiff: 130,
  selfLabel: 200,
  pkgSelfLabel: 150,
  labelFee: 130,
  labelDiff: 130,
  selfTax: 190,
  pkgSelfTax: 150,
  taxCost: 120,
  taxDiff: 130,
  pkgSelfTotal: 150,
  totalAmount: 150,
  // Rộng hơn các cột chênh lệch khác vì header còn chứa nút lọc.
  totalDiff: 172,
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

function diffCls(n: number | null | undefined): string {
  if (n == null) return "";
  return Math.abs(n) < 0.005 ? "text-zinc-500" : "text-red-600 font-semibold";
}

/** Nền so le THEO PACKAGE (đục 100% để cột ghim không bị chữ bên dưới xuyên qua). */
function packageBg(colorIdx: number): string {
  return colorIdx % 2 === 0 ? "bg-white" : "bg-sky-50";
}

/**
 * Bảng đối soát giá vốn TỰ TÍNH — dựng theo đúng cơ chế bảng "Chi tiết đối soát" của giá vốn:
 * table-fixed + width cộng dồn, 4 cột trái ghim cứng (payment date / order / package / SKU), số
 * theo PACKAGE chỉ hiện ở DÒNG ĐẦU của package, dòng cùng package tô chung màu (so le giữa các
 * package), hàng TỔNG ghim ngay dưới header.
 */
export function SupplierCostRecordsTable({
  jobId,
  rows,
  totals,
  totalDiffOptions,
  selectedTotalDiffs,
  onTotalDiffFilterChange,
  noteOptions,
  selectedNotes,
  onNoteFilterChange,
  paymentDateOptions,
  selectedPaymentDates,
  onPaymentDateFilterChange,
  partnerOptions,
  selectedPartners,
  onPartnerFilterChange,
  selectable,
  selectedPackages,
  onSelectedPackagesChange,
}: {
  jobId: string;
  rows: SupplierCostRecord[];
  /** Hàng TỔNG do BE tính trên TOÀN BỘ dòng khớp bộ lọc (không cộng từ trang đang xem). */
  totals: SupplierCostTotals | null;
  /** Các giá trị "Chênh lệch tổng" của TOÀN BỘ lần đối soát (BE trả) — nguồn cho dropdown lọc. */
  totalDiffOptions: number[];
  /** Giá trị đang tick; null = không lọc (hiện tất cả, kể cả dòng chưa có chênh lệch). */
  selectedTotalDiffs: Set<string> | null;
  onTotalDiffFilterChange: (values: Set<string> | null) => void;
  /** Các giá trị "Ghi chú" của TOÀN BỘ lần đối soát (BE trả); chuỗi rỗng = chưa có ghi chú. */
  noteOptions: string[];
  selectedNotes: Set<string> | null;
  onNoteFilterChange: (values: Set<string> | null) => void;
  /** Các ngày thanh toán (yyyy-MM-dd) của TOÀN BỘ lần đối soát — nguồn cho dropdown lọc của cột. */
  paymentDateOptions: string[];
  selectedPaymentDates: Set<string> | null;
  onPaymentDateFilterChange: (values: Set<string> | null) => void;
  /** Các XƯỞNG của TOÀN BỘ lần đối soát (BE trả) — nguồn cho dropdown lọc cột Partner. */
  partnerOptions: string[];
  selectedPartners: Set<string> | null;
  onPartnerFilterChange: (values: Set<string> | null) => void;
  /**
   * Bật cột tích chọn ở ngoài cùng bên trái — chỉ khi đang lọc đơn LỆCH, vì chức năng "đối soát lại
   * theo bảng giá" chỉ dùng cho các package lệch.
   */
  selectable: boolean;
  /** PACKAGE_ID đang tích (tích theo package: package 2 dòng thì 1 ô cho cả 2). */
  selectedPackages: Set<string>;
  onSelectedPackagesChange: (values: Set<string>) => void;
}) {
  // Dropdown lọc nhận chuỗi: đưa số về đúng 2 chữ số như ô trên bảng để tick khớp giá trị đang thấy.
  const diffFilterValues = useMemo(
    () => totalDiffOptions.map((v) => v.toFixed(2)),
    [totalDiffOptions],
  );

  const keyW = useMemo(
    () => ({
      orderId: fitWidth("S_ORDER_ID", rows, (r) => r.orderId),
      packageId: fitWidth("PACKAGE_ID", rows, (r) => r.packageId),
      burgerSku: fitWidthSku("BURGER_SKU", rows, (r) => r.sku),
      supSku: fitWidthSku("SUP_SKU", rows, (r) => r.ffSku),
    }),
    [rows],
  );

  // firstOfPackage (hiện số package ở dòng đầu) + colorIdx (tô so le theo package) + span (số
  // dòng của package, để ô tích chọn gộp cả nhóm thành MỘT ô).
  const pkgMeta = useMemo(() => {
    const out: { first: boolean; colorIdx: number; span: number }[] = [];
    let colorIdx = -1;
    let prevKey: string | null = null;
    let firstIdx = 0;
    for (const [i, r] of rows.entries()) {
      const key = `${r.orderId}|${r.packageId}`;
      const first = key !== prevKey;
      if (first) {
        colorIdx += 1;
        firstIdx = i;
      } else {
        const head = out[firstIdx];
        if (head) {
          head.span += 1;
        }
      }
      out.push({ first, colorIdx, span: 1 });
      prevKey = key;
    }
    return out;
  }, [rows]);

  /** Package (khác nhau) đang hiện ở trang này — nguồn cho ô tích tất cả ở header. */
  const pagePackageIds = useMemo(
    () => Array.from(new Set(rows.map((r) => r.packageId))),
    [rows],
  );
  const allPageSelected =
    pagePackageIds.length > 0 && pagePackageIds.every((id) => selectedPackages.has(id));

  /**
   * Tích tất cả / bỏ tích tất cả — chỉ tác động các package của TRANG ĐANG XEM, còn lựa chọn ở
   * trang khác giữ nguyên (người dùng chọn dần qua nhiều trang rồi mới bấm đối soát lại).
   */
  const toggleAllOnPage = () => {
    const next = new Set(selectedPackages);
    for (const id of pagePackageIds) {
      if (allPageSelected) {
        next.delete(id);
      } else {
        next.add(id);
      }
    }
    onSelectedPackagesChange(next);
  };

  const toggle = (packageId: string) => {
    const next = new Set(selectedPackages);
    if (!next.delete(packageId)) {
      next.add(packageId);
    }
    onSelectedPackagesChange(next);
  };

  // Offset ghim = width cộng dồn của các cột trái đứng trước (giống bảng Import report).
  // Cột tích chọn chỉ tồn tại khi đang lọc đơn lệch → không bật thì mọi offset lùi về như cũ.
  const wCheck = selectable ? W_FIXED.check : 0;
  const lPayment = wCheck;
  const lAccepted = lPayment + W_FIXED.paymentDate;
  const lOrder = lAccepted + W_FIXED.acceptedDate;
  const lPackage = lOrder + keyW.orderId;
  const lBurger = lPackage + keyW.packageId;
  const lSup = lBurger + keyW.burgerSku;

  const totalWidth =
    wCheck +
    W_FIXED.paymentDate +
    W_FIXED.acceptedDate +
    keyW.orderId +
    keyW.packageId +
    keyW.burgerSku +
    keyW.supSku +
    W_FIXED.state +
    W_FIXED.quantity +
    W_FIXED.side +
    W_FIXED.front +
    W_FIXED.back +
    W_FIXED.otherSides +
    W_FIXED.country +
    W_FIXED.shippingMethod +
    W_FIXED.partner +
    W_FIXED.selfBase +
    W_FIXED.pkgSelfBase +
    W_FIXED.baseCost +
    W_FIXED.baseDiff +
    W_FIXED.selfShip +
    W_FIXED.pkgSelfShip +
    W_FIXED.shippingFee +
    W_FIXED.shipDiff +
    W_FIXED.selfLabel +
    W_FIXED.pkgSelfLabel +
    W_FIXED.labelFee +
    W_FIXED.labelDiff +
    W_FIXED.selfTax +
    W_FIXED.pkgSelfTax +
    W_FIXED.taxCost +
    W_FIXED.taxDiff +
    W_FIXED.pkgSelfTotal +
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
          {selectable ? <col style={{ width: W_FIXED.check }} /> : null}
          <col style={{ width: W_FIXED.paymentDate }} />
          <col style={{ width: W_FIXED.acceptedDate }} />
          <col style={{ width: keyW.orderId }} />
          <col style={{ width: keyW.packageId }} />
          <col style={{ width: keyW.burgerSku }} />
          <col style={{ width: keyW.supSku }} />
          <col style={{ width: W_FIXED.state }} />
          <col style={{ width: W_FIXED.quantity }} />
          <col style={{ width: W_FIXED.side }} />
          <col style={{ width: W_FIXED.front }} />
          <col style={{ width: W_FIXED.back }} />
          <col style={{ width: W_FIXED.otherSides }} />
          <col style={{ width: W_FIXED.country }} />
          <col style={{ width: W_FIXED.shippingMethod }} />
          <col style={{ width: W_FIXED.partner }} />
          <col style={{ width: W_FIXED.selfBase }} />
          <col style={{ width: W_FIXED.pkgSelfBase }} />
          <col style={{ width: W_FIXED.baseCost }} />
          <col style={{ width: W_FIXED.baseDiff }} />
          <col style={{ width: W_FIXED.selfShip }} />
          <col style={{ width: W_FIXED.pkgSelfShip }} />
          <col style={{ width: W_FIXED.shippingFee }} />
          <col style={{ width: W_FIXED.shipDiff }} />
          <col style={{ width: W_FIXED.selfLabel }} />
          <col style={{ width: W_FIXED.pkgSelfLabel }} />
          <col style={{ width: W_FIXED.labelFee }} />
          <col style={{ width: W_FIXED.labelDiff }} />
          <col style={{ width: W_FIXED.selfTax }} />
          <col style={{ width: W_FIXED.pkgSelfTax }} />
          <col style={{ width: W_FIXED.taxCost }} />
          <col style={{ width: W_FIXED.taxDiff }} />
          <col style={{ width: W_FIXED.pkgSelfTotal }} />
          <col style={{ width: W_FIXED.totalAmount }} />
          <col style={{ width: W_FIXED.totalDiff }} />
          <col style={{ width: W_FIXED.invoiceNo }} />
          <col style={{ width: W_FIXED.status }} />
          <col style={{ width: W_FIXED.note }} />
        </colgroup>

        <thead>
          <tr style={{ height: 36 }}>
            {selectable ? (
              <th style={headSticky(0)} className={TH + " text-center"}>
                <input
                  type="checkbox"
                  checked={allPageSelected}
                  onChange={toggleAllOnPage}
                  disabled={pagePackageIds.length === 0}
                  aria-label={
                    allPageSelected
                      ? "Bỏ tích toàn bộ package ở trang này"
                      : "Tích toàn bộ package ở trang này"
                  }
                  title={
                    allPageSelected
                      ? "Bỏ tích toàn bộ package ở trang này"
                      : "Tích toàn bộ package ở trang này"
                  }
                  className="h-3.5 w-3.5 cursor-pointer accent-brand-navy"
                />
              </th>
            ) : null}
            <th style={{ ...headSticky(lPayment), textOverflow: "clip" }} className={TH}>
              <span className="inline-flex items-center gap-1">
                Payment date
                <ClFilterDropdown
                  allValues={paymentDateOptions}
                  selectedValues={selectedPaymentDates}
                  onApplyFilter={onPaymentDateFilterChange}
                />
              </span>
            </th>
            <th style={headSticky(lAccepted)} className={TH}>
              Accepted date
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
              Status
            </th>
            <th style={stickyHeadStyle} className={TH + " text-right"}>
              Quantity
            </th>
            <th style={stickyHeadStyle} className={TH + " text-right"}>
              Side
            </th>
            <th style={stickyHeadStyle} className={TH + " text-right"}>
              Front
            </th>
            <th style={stickyHeadStyle} className={TH + " text-right"}>
              Back
            </th>
            <th style={stickyHeadStyle} className={TH + " text-right"}>
              Other sides
            </th>
            <th style={stickyHeadStyle} className={TH}>
              Country
            </th>
            <th style={stickyHeadStyle} className={TH}>
              Shipping method
            </th>
            <th
              style={{ ...stickyHeadStyle, textOverflow: "clip" }}
              className={TH}
            >
              <span className="inline-flex items-center gap-1">
                Partner
                <ClFilterDropdown
                  allValues={partnerOptions}
                  selectedValues={selectedPartners}
                  onApplyFilter={onPartnerFilterChange}
                />
              </span>
            </th>
            <th style={stickyHeadStyle} className={TH_SELF + " text-right"}>
              SUP_COST
            </th>
            <th style={stickyHeadStyle} className={TH_SELF + " text-right"}>
              Tổng base/pkg
            </th>
            <th style={stickyHeadStyle} className={TH_WS + " text-right"}>
              Base xưởng
            </th>
            <th style={stickyHeadStyle} className={TH_DIFF + " text-right"}>
              Chênh lệch base
            </th>
            <th style={stickyHeadStyle} className={TH_SELF + " text-right"}>
              SUP_SHIPPING_FEE
            </th>
            <th style={stickyHeadStyle} className={TH_SELF + " text-right"}>
              Tổng ship/pkg
            </th>
            <th style={stickyHeadStyle} className={TH_WS + " text-right"}>
              Shipping fee xưởng
            </th>
            <th style={stickyHeadStyle} className={TH_DIFF + " text-right"}>
              Chênh lệch ship
            </th>
            <th style={stickyHeadStyle} className={TH_SELF + " text-right"}>
              SUP_LABEL_COST
            </th>
            <th style={stickyHeadStyle} className={TH_SELF + " text-right"}>
              Tổng label/pkg
            </th>
            <th style={stickyHeadStyle} className={TH_WS + " text-right"}>
              Label xưởng
            </th>
            <th style={stickyHeadStyle} className={TH_DIFF + " text-right"}>
              Chênh lệch label
            </th>
            <th style={stickyHeadStyle} className={TH_SELF + " text-right"}>
              SUP_TAX_COST
            </th>
            <th style={stickyHeadStyle} className={TH_SELF + " text-right"}>
              Tổng tax/pkg
            </th>
            <th style={stickyHeadStyle} className={TH_WS + " text-right"}>
              Tax xưởng
            </th>
            <th style={stickyHeadStyle} className={TH_DIFF + " text-right"}>
              Chênh lệch tax
            </th>
            <th style={stickyHeadStyle} className={TH_SELF + " text-right"}>
              Tổng package
            </th>
            <th style={stickyHeadStyle} className={TH_WS + " text-right"}>
              Tổng theo xưởng
            </th>
            {/* textOverflow clip: class dùng chung có text-ellipsis, thêm nút lọc vào là tràn
                và hiện dấu "…" ngay sau cái phễu. */}
            <th
              style={{ ...stickyHeadStyle, textOverflow: "clip" }}
              className={TH_DIFF + " text-right"}
            >
              <span className="inline-flex items-center gap-1">
                Chênh lệch tổng
                <ClFilterDropdown
                  allValues={diffFilterValues}
                  selectedValues={selectedTotalDiffs}
                  onApplyFilter={onTotalDiffFilterChange}
                  isMoney
                />
              </span>
            </th>
            <th style={stickyHeadStyle} className={TH}>
              Invoice no.
            </th>
            <th style={stickyHeadStyle} className={TH}>
              Trạng thái
            </th>
            <th style={stickyHeadStyle} className={TH}>
              <span className="inline-flex items-center gap-1">
                Ghi chú
                <ClFilterDropdown
                  allValues={noteOptions}
                  selectedValues={selectedNotes}
                  onApplyFilter={onNoteFilterChange}
                />
              </span>
            </th>
          </tr>

          {totals ? (
            <tr
              className="bg-amber-100 font-bold border-b border-zinc-300 text-slate-900"
              style={{ height: 36 }}
            >
              {selectable ? (
                <td
                  style={totalSticky(0)}
                  className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"
                />
              ) : null}
              <td
                style={totalSticky(lPayment)}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 font-bold text-center"
              >
                TỔNG
              </td>
              <td
                style={totalSticky(lAccepted)}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"
              />
              <td
                style={totalSticky(lOrder)}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"
              />
              <td
                style={totalSticky(lPackage)}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"
              />
              <td
                style={totalSticky(lBurger)}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"
              />
              <td
                style={totalSticky(lSup)}
                className={"border-r border-b border-zinc-300 bg-amber-100 px-3 py-2" + STICKY_EDGE}
              />
              <td
                style={stickyTotalStyle}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"
              />
              <td
                style={stickyTotalStyle}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"
              />
              <td
                style={stickyTotalStyle}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"
              />
              <td
                style={stickyTotalStyle}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"
              />
              <td
                style={stickyTotalStyle}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"
              />
              <td
                style={stickyTotalStyle}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"
              />
              <td
                style={stickyTotalStyle}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"
              />
              <td
                style={stickyTotalStyle}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"
              />
              <td
                style={stickyTotalStyle}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"
              />
              <td
                style={stickyTotalStyle}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold"
              >
                {fmtNum(totals.selfBase)}
              </td>
              <td
                style={stickyTotalStyle}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold"
              >
                {fmtNum(totals.pkgSelfBase)}
              </td>
              <td
                style={stickyTotalStyle}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold"
              >
                {fmtNum(totals.baseCost)}
              </td>
              <td
                style={stickyTotalStyle}
                className={
                  "border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold " +
                  diffCls(totals.baseDiff)
                }
              >
                {fmtNum(totals.baseDiff)}
              </td>
              <td
                style={stickyTotalStyle}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold"
              >
                {fmtNum(totals.selfShip)}
              </td>
              <td
                style={stickyTotalStyle}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold"
              >
                {fmtNum(totals.pkgSelfShip)}
              </td>
              <td
                style={stickyTotalStyle}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold"
              >
                {fmtNum(totals.shippingFee)}
              </td>
              <td
                style={stickyTotalStyle}
                className={
                  "border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold " +
                  diffCls(totals.shipDiff)
                }
              >
                {fmtNum(totals.shipDiff)}
              </td>
              <td
                style={stickyTotalStyle}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold"
              >
                {fmtNum(totals.selfLabel)}
              </td>
              <td
                style={stickyTotalStyle}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold"
              >
                {fmtNum(totals.pkgSelfLabel)}
              </td>
              <td
                style={stickyTotalStyle}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold"
              >
                {fmtNum(totals.labelFee)}
              </td>
              <td
                style={stickyTotalStyle}
                className={
                  "border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold " +
                  diffCls(totals.labelDiff)
                }
              >
                {fmtNum(totals.labelDiff)}
              </td>
              <td
                style={stickyTotalStyle}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold"
              >
                {fmtNum(totals.selfTax)}
              </td>
              <td
                style={stickyTotalStyle}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold"
              >
                {fmtNum(totals.pkgSelfTax)}
              </td>
              <td
                style={stickyTotalStyle}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold"
              >
                {fmtNum(totals.taxCost)}
              </td>
              <td
                style={stickyTotalStyle}
                className={
                  "border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold " +
                  diffCls(totals.taxDiff)
                }
              >
                {fmtNum(totals.taxDiff)}
              </td>
              <td
                style={stickyTotalStyle}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold"
              >
                {fmtNum(totals.pkgSelfTotal)}
              </td>
              <td
                style={stickyTotalStyle}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold"
              >
                {fmtNum(totals.totalAmount)}
              </td>
              <td
                style={stickyTotalStyle}
                className={
                  "border-r border-b border-zinc-300 bg-amber-100 px-3 py-2 text-right font-mono font-bold " +
                  diffCls(totals.totalDiff)
                }
              >
                {fmtNum(totals.totalDiff)}
              </td>
              <td
                style={stickyTotalStyle}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"
              />
              <td
                style={stickyTotalStyle}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"
              />
              <td
                style={stickyTotalStyle}
                className="border-r border-b border-zinc-300 bg-amber-100 px-3 py-2"
              />
            </tr>
          ) : null}
        </thead>

        <tbody>
          {rows.map((r, i) => {
            const meta = pkgMeta[i] ?? { first: true, colorIdx: 0, span: 1 };
            const head = meta.first;
            // Dòng chưa tra được giá: nền hổ phách để nhìn ra ngay package bị hụt tiền.
            const bg = r.priced ? packageBg(meta.colorIdx) : "bg-amber-50";
            const badge = STATUS_BADGE[r.reconStatus];
            const pkg = (value: number | null) => (head ? fmtNum(value) : "");
            return (
              <tr
                key={r.id ?? `${r.packageId}-${i}`}
                className="hover:bg-amber-50/50 transition-colors"
              >
                {selectable && head ? (
                  <td
                    style={bodySticky(0)}
                    rowSpan={meta.span}
                    className={
                      "border-r border-b border-zinc-100 px-3 py-2 text-center align-middle " + bg
                    }
                  >
                    <input
                      type="checkbox"
                      checked={selectedPackages.has(r.packageId)}
                      onChange={() => toggle(r.packageId)}
                      aria-label={`Chọn package ${r.packageId || r.orderId}`}
                      className="h-3.5 w-3.5 cursor-pointer accent-brand-navy"
                    />
                  </td>
                ) : null}
                <td style={bodySticky(lPayment)} className={cellCls(bg)}>
                  {fmtDate(r.paymentDate)}
                </td>
                <td style={bodySticky(lAccepted)} className={cellCls(bg)}>
                  {fmtDate(r.acceptedDate)}
                </td>
                <td style={bodySticky(lOrder)} className={cellCls(bg) + " font-mono"}>
                  {fmtText(r.orderId)}
                </td>
                <td style={bodySticky(lPackage)} className={cellCls(bg) + " font-mono"}>
                  {fmtText(r.packageId)}
                </td>
                <td
                  style={bodySticky(lBurger)}
                  className={
                    "overflow-hidden border-r border-b border-zinc-100 px-2 py-1.5 align-top text-zinc-700 font-mono " +
                    bg
                  }
                  title={r.sku ?? undefined}
                >
                  <div className="text-[11px] leading-tight whitespace-normal break-all line-clamp-2">
                    {fmtText(r.sku)}
                  </div>
                </td>
                <td
                  style={bodySticky(lSup)}
                  className={
                    "overflow-hidden border-r border-b border-zinc-100 px-2 py-1.5 align-top text-zinc-700 font-mono " +
                    bg +
                    STICKY_EDGE
                  }
                  title={r.missingReason ?? r.ffSku ?? undefined}
                >
                  <div className="text-[11px] leading-tight whitespace-normal break-all line-clamp-2">
                    {fmtText(r.ffSku)}
                  </div>
                </td>
                <td className={cellCls(bg)}>{fmtText(r.state)}</td>
                <td className={cellCls(bg) + " text-right font-mono"}>{fmtCount(r.qty)}</td>
                <td className={cellCls(bg) + " text-right font-mono"}>
                  {fmtCount(r.sideFront + r.sideBack + r.sideOther)}
                </td>
                <td className={cellCls(bg) + " text-right font-mono"}>{fmtCount(r.sideFront)}</td>
                <td className={cellCls(bg) + " text-right font-mono"}>{fmtCount(r.sideBack)}</td>
                <td className={cellCls(bg) + " text-right font-mono"}>{fmtCount(r.sideOther)}</td>
                <td className={cellCls(bg)}>{fmtText(r.country)}</td>
                <td className={cellCls(bg)}>{fmtText(r.shippingMethod)}</td>
                <td className={cellCls(bg)}>{head ? fmtText(r.partner) : ""}</td>

                <td className={cellCls(bg) + " text-right font-mono"}>{fmtNum(r.selfBase)}</td>
                <td className={cellCls(bg) + " text-right font-mono"}>{pkg(r.pkgSelfBase)}</td>
                <td className={cellCls(bg) + " text-right font-mono"}>{pkg(r.baseCost)}</td>
                <td className={DIFF_CELL + " text-right font-mono " + diffCls(r.baseDiff)}>
                  {pkg(r.baseDiff)}
                </td>

                <td className={cellCls(bg) + " text-right font-mono"}>{fmtNum(r.selfShip)}</td>
                <td className={cellCls(bg) + " text-right font-mono"}>{pkg(r.pkgSelfShip)}</td>
                <td className={cellCls(bg) + " text-right font-mono"}>{pkg(r.shippingFee)}</td>
                <td className={DIFF_CELL + " text-right font-mono " + diffCls(r.shipDiff)}>
                  {pkg(r.shipDiff)}
                </td>

                <td className={cellCls(bg) + " text-right font-mono"}>{fmtNum(r.selfLabel)}</td>
                <td className={cellCls(bg) + " text-right font-mono"}>{pkg(r.pkgSelfLabel)}</td>
                <td className={cellCls(bg) + " text-right font-mono"}>{pkg(r.labelFee)}</td>
                <td className={DIFF_CELL + " text-right font-mono " + diffCls(r.labelDiff)}>
                  {pkg(r.labelDiff)}
                </td>

                <td className={cellCls(bg) + " text-right font-mono"}>{fmtNum(r.selfTax)}</td>
                <td className={cellCls(bg) + " text-right font-mono"}>{pkg(r.pkgSelfTax)}</td>
                <td className={cellCls(bg) + " text-right font-mono"}>{pkg(r.taxCost)}</td>
                <td className={DIFF_CELL + " text-right font-mono " + diffCls(r.taxDiff)}>
                  {pkg(r.taxDiff)}
                </td>

                <td className={cellCls(bg) + " text-right font-mono"}>{pkg(r.pkgSelfTotal)}</td>
                <td className={cellCls(bg) + " text-right font-mono"}>{pkg(r.totalAmount)}</td>
                <td className={DIFF_CELL + " text-right font-mono " + diffCls(r.totalDiff)}>
                  {pkg(r.totalDiff)}
                </td>
                <td className={cellCls(bg)}>{head ? fmtText(r.invoiceNo) : ""}</td>
                <td className={cellCls(bg)}>
                  {head ? (
                    <span className={`rounded-full px-2 py-0.5 text-xs font-semibold ${badge.cls}`}>
                      {badge.label}
                    </span>
                  ) : (
                    ""
                  )}
                </td>
                <td className={noteCellCls(bg)}>
                  {head ? <NoteCell jobId={jobId} record={r} /> : null}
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
 * Ô ghi chú theo PACKAGE — giống hệt bảng "Chi tiết đối soát" của giá vốn cũ, có 2 chế độ:
 * - Xem: hiện text (tự xuống dòng) + nút bút chì để sửa.
 * - Sửa: textarea tự co chiều cao, kèm nút ✓ (lưu, Ctrl+Enter) và ✕ (huỷ, Esc).
 *
 * Hệ thống tự ghi nhãn "refund" / "đã trả và refund" khi áp file xưởng, kế toán sửa đè được. Chỉ
 * gọi API khi nội dung đổi so với gốc; dòng không có order id thì không cho sửa.
 */
function NoteCell({ jobId, record }: { jobId: string; record: SupplierCostRecord }) {
  const saveNote = useSaveSupplierCostNote(jobId);
  const [editing, setEditing] = useState(false);
  const [draft, setDraft] = useState(record.note);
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

  if (record.orderId === "") {
    return <span className="text-zinc-400">—</span>;
  }

  const startEdit = () => {
    setDraft(record.note);
    setEditing(true);
  };

  const cancel = () => {
    setDraft(record.note);
    setEditing(false);
  };

  const save = () => {
    const trimmed = draft.trim();
    if (trimmed !== record.note.trim()) {
      saveNote.mutate({ orderId: record.orderId, packageId: record.packageId, note: trimmed });
    }
    setEditing(false);
  };

  if (editing) {
    return (
      <div className="flex w-full items-start gap-1">
        <textarea
          ref={textareaRef}
          value={draft}
          maxLength={1000}
          rows={1}
          placeholder="Nhập ghi chú…"
          aria-label={`Ghi chú cho package ${record.packageId || record.orderId}`}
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
          <Check className="h-3.5 w-3.5" />
        </button>
        <button
          type="button"
          onClick={cancel}
          title="Huỷ (Esc)"
          aria-label="Huỷ sửa ghi chú"
          className="shrink-0 rounded p-1 text-red-500 hover:bg-red-50"
        >
          <X className="h-3.5 w-3.5" />
        </button>
      </div>
    );
  }

  return (
    <div className="group flex w-full items-start gap-1">
      <span className="min-w-0 flex-1 whitespace-pre-wrap [overflow-wrap:anywhere] leading-snug">
        {record.note ? record.note : <span className="text-zinc-400">Thêm ghi chú…</span>}
      </span>
      <button
        type="button"
        onClick={startEdit}
        title="Sửa ghi chú"
        aria-label={`Sửa ghi chú cho package ${record.packageId || record.orderId}`}
        className="shrink-0 rounded p-1 text-zinc-400 opacity-0 transition-opacity hover:bg-zinc-100 hover:text-zinc-600 focus:opacity-100 group-hover:opacity-100"
      >
        <Pencil className="h-3.5 w-3.5" />
      </button>
    </div>
  );
}
