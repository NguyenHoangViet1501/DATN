"use client";

import { useMemo } from "react";
import type { CSSProperties, ReactNode, RefObject } from "react";
import type {
  LineRecon,
  OrderRecon,
  ReconStatus,
} from "@/features/revenue/schemas/reconciliation-schema";
import type {
  SaleReportLine,
  SaleReportOrder,
} from "@/features/revenue/schemas/sale-report-import-schema";

interface Col {
  key: string;
  label: string;
  /** {@code orderRecon} mang dữ liệu cấp order (vd seller_tier đã resolve theo payment_date). */
  get: (o: SaleReportOrder, l: SaleReportLine, orderRecon?: OrderRecon) => ReactNode;
  mono?: boolean;
  /** Cho phép xuống dòng đầy đủ (hàng tự cao) thay vì giữ 1 dòng — dùng cho cột chữ dài (product). */
  wrap?: boolean;
}

interface PinnedCol extends Col {
  width: number;
}

/** Cột ghim cứng bên trái (định danh cần thấy khi cuộn ngang). */
const PINNED: PinnedCol[] = [
  {
    // Hẹp lại + cho wrap: ngày và giờ tự xuống 2 dòng (1 dòng ngày, 1 dòng giờ) → tiết kiệm bề ngang.
    key: "payment_date",
    label: "Payment date",
    width: 92,
    wrap: true,
    get: (_o, l) => fmtDateTime(l.paymentDate),
  },
  { key: "order_id", label: "Order ID", width: 165, mono: true, get: (o) => o.orderId },
  { key: "package_id", label: "Package", width: 110, get: (_o, l) => l.packageId },
  { key: "seller_id", label: "Seller ID", width: 90, get: (o) => o.sellerId },
  {
    key: "seller_tier",
    label: "Seller tier",
    width: 80,
    get: (_o, _l, r) => {
      if (r?.sellerTier == null) {
        return null;
      }
      const text = `Tier ${r.sellerTier}`;
      return r.tierEdited ? (
        <span title="Đã sửa tier tay (import file sửa đối soát)" className="font-medium text-sky-700">
          ✎ {text}
        </span>
      ) : (
        text
      );
    },
  },
  { key: "product_name", label: "Product", width: 150, wrap: true, get: (_o, l) => l.productName },
  { key: "sku", label: "SKU", width: 175, mono: true, wrap: true, get: (_o, l) => l.sku },
  { key: "partner_name", label: "Partner", width: 96, wrap: true, get: (o) => o.partnerName },
];
const PINNED_LEFT: number[] = PINNED.map((_, i) =>
  PINNED.slice(0, i).reduce((sum, c) => sum + c.width, 0),
);

/** Cột KHÔNG cần đối chiếu — dồn về 1 bên (cuộn ngang). 4 trường đối chiếu tách sang khối phải. */
const SCROLL: Col[] = [
  { key: "shipping_seq", label: "Ship seq", get: (_o, l) => l.shippingSeq },
  { key: "ff_sku", label: "FF SKU", mono: true, get: (_o, l) => l.ffSku },
  { key: "qty", label: "Qty", get: (_o, l) => l.qty },
  { key: "side", label: "Side", get: (_o, l) => l.side },
  { key: "addons", label: "Addons", get: (_o, l) => l.addons },
  { key: "production_method", label: "Production", get: (_o, l) => l.productionMethod },
  { key: "shipping_method", label: "Ship method", get: (_o, l) => l.shippingMethod },
  { key: "shipping_group", label: "Ship group", get: (_o, l) => l.shippingGroup },
  { key: "status", label: "Status", get: (o) => o.status },
  { key: "country", label: "Country", get: (o) => o.country },
  { key: "add_state", label: "State", get: (_o, l) => l.addState },
  { key: "zip_code", label: "Zip", get: (_o, l) => l.zipCode },
  { key: "buyer_paid", label: "Buyer paid", get: (_o, l) => fmtNum(l.sellerPaid) },
  { key: "refund_amount", label: "Refund", get: (_o, l) => fmtNum(l.refundAmount) },
  { key: "order_date", label: "Order date", get: (_o, l) => fmtDateTime(l.orderDate) },
  { key: "tracking_code", label: "Tracking", mono: true, get: (_o, l) => l.trackingCode },
];

const HEADER_TH =
  "border-r border-b border-zinc-300 bg-zinc-100 px-2 py-2 text-left font-semibold whitespace-nowrap";
const HEADER_TH_REPORT =
  "border-r border-b border-emerald-300 bg-emerald-100 px-2 py-2 text-left font-semibold whitespace-nowrap";
const HEADER_TH_CALC =
  "border-r border-b border-amber-300 bg-amber-100 px-2 py-2 text-left font-semibold whitespace-nowrap";
const HEADER_TH_DIFF =
  "border-r border-b border-red-300 bg-red-100 px-2 py-2 text-left font-semibold whitespace-nowrap";
const HEADER_TH_BLUE =
  "border-r border-b border-sky-300 bg-sky-100 px-2 py-2 text-left font-semibold whitespace-nowrap";

/** 1 thành phần đối chiếu PER-LINE: report (CSV, theo dòng) ⟷ số mình tự tính (theo dòng). */
interface PairCol {
  key: string;
  label: string;
  report: boolean;
  /** Cột chênh lệch (tô nền đỏ). */
  diff?: boolean;
  /** Cột tổng/buyer paid (tô nền xanh nước biển). */
  blue?: boolean;
  get: (
    l: SaleReportLine,
    lr: LineRecon | undefined,
    orderRecon?: OrderRecon,
    firstLine?: boolean,
  ) => ReactNode;
}

const PAIR_COLUMNS: PairCol[] = [
  // Base report (BUYER_COST) là giá PER-UNIT → ×qty để so cùng cơ sở với "Base (tính)" (đã ×qty).
  // Thứ tự: base thuần → phí in → tổng base tính → base report → lệch base.
  // Base thuần (tier×qty + priority) = tổng − phí in; phí in = FRONT_BACK + SLEEVE.
  { key: "base_pure_sf", label: "Base (tính)", report: false, get: (_l, r) => fmtNum(basePure(r)) },
  { key: "print_sf", label: "Phí in (tính)", report: false, get: (_l, r) => fmtNum(r?.printSelf) },
  // "Tổng base tính" = base thuần + phí in (= base_self cũ); dùng để so "Lệch base" với report.
  {
    key: "base_sf",
    label: "Tổng base tính",
    report: false,
    get: (_l, r) => editedCell(r?.baseLine, r?.baseEdited),
  },
  { key: "base_rp", label: "Base (report)", report: true, get: (l) => fmtNum(baseReport(l)) },
  {
    key: "base_diff",
    label: "Lệch base",
    report: false,
    diff: true,
    get: (l, r) => diffCell(compDiff(r?.baseLine, baseReport(l))),
  },
  {
    key: "ship_sf",
    label: "Ship (tính)",
    report: false,
    get: (_l, r) => editedCell(r?.shipSelf, r?.shipEdited),
  },
  { key: "ship_rp", label: "Ship (report)", report: true, get: (l) => fmtNum(l.systemShippingFee) },
  {
    key: "ship_diff",
    label: "Lệch ship",
    report: false,
    diff: true,
    get: (l, r) => diffCell(compDiff(r?.shipSelf, l.systemShippingFee)),
  },
  // Tax (tính) tách 3 cột: VAT tính + Tax nhập khẩu (Spire/Helia) = Tổng tax tính. VAT = taxSelf − phụ phí.
  { key: "tax_vat_sf", label: "Tax VAT/IOSS (tính)", report: false, get: (_l, r) => fmtNum(vatSelf(r)) },
  {
    key: "tax_surcharge_sf",
    label: "Tax nhập khẩu (tính)",
    report: false,
    get: (_l, r) => fmtNum(r?.taxSurcharge),
  },
  {
    key: "tax_sf",
    label: "Tổng tax (tính)",
    report: false,
    get: (_l, r) => editedCell(r?.taxSelf, r?.taxEdited),
  },
  { key: "tax_rp", label: "Tax (report)", report: true, get: (l) => fmtNum(l.systemTax) },
  {
    key: "tax_diff",
    label: "Lệch tax",
    report: false,
    diff: true,
    get: (l, r) => diffCell(compDiff(r?.taxSelf, l.systemTax)),
  },
  {
    key: "total_sf",
    label: "Tổng (tính)",
    report: false,
    blue: true,
    get: (_l, r) => fmtNum(r?.lineTotal),
  },
  {
    key: "discount",
    label: "Discount",
    report: true,
    get: (l) => fmtNum(l.discount),
  },
  // Buyer paid (tính) = tổng tự tính + ProActive (giống cột BUYER_PAID của report).
  {
    key: "buyer_sf",
    label: "Buyer paid (tính)",
    report: false,
    blue: true,
    get: (_l, r) => (r ? fmtNum((r.lineTotal ?? 0) + (r.scanFee ?? 0)) : "—"),
  },
  {
    key: "total_rp",
    label: "Tổng (report)",
    report: true,
    blue: true,
    get: (l) => fmtNum(l.sellerPaid),
  },
  // Chênh lệch giữa giá Tier 6 và giá Tier 0 (Starter)
  {
    key: "t6_t0_diff",
    label: "Lệch T6 - T0",
    report: false,
    get: (_l, r) => (r?.tierDiffT6T0 != null ? fmtNum(r.tierDiffT6T0) : "—"),
  },
  // Phiên bản giá đã dùng khi tính dòng — file + ngày import (hover xem đầy đủ). Để sau nhìn lại
  // biết "đối soát này tính bằng giá của file/lần import nào".
  { key: "price_ver", label: "Phiên bản giá", report: false, get: (_l, r) => priceVersion(r) },
];

/**
 * Phiên bản giá (xưởng / KM) đã dùng: hiện ĐỦ tên file (tự xuống dòng) + ngày import nhỏ bên dưới;
 * tooltip lặp lại đầy đủ để hover xem nhanh. KHÔNG cắt giữa tên nữa (trước đây "…" nên không đọc hết).
 */
function priceVersion(r: LineRecon | undefined): ReactNode {
  if (!r) {
    return "—";
  }
  const fx = r.factoryBatchFile;
  const km = r.promotionBatchFile;
  if (!fx && !km) {
    return "—"; // giá ghi trước khi bật versioning (batch_id null) hoặc dòng thiếu giá
  }
  const title = [
    fx ? `Giá xưởng: ${fx}${r.factoryBatchAt ? ` (${fmtDateTime(r.factoryBatchAt)})` : ""}` : null,
    km ? `KM: ${km}${r.promotionBatchAt ? ` (${fmtDateTime(r.promotionBatchAt)})` : ""}` : null,
  ]
    .filter(Boolean)
    .join("\n");
  return (
    <span title={title} className="flex max-w-[260px] flex-col gap-1 whitespace-normal break-words">
      {fx ? <BatchLine prefix="GX" file={fx} at={r.factoryBatchAt} /> : null}
      {km ? <BatchLine prefix="KM" file={km} at={r.promotionBatchAt} accent /> : null}
    </span>
  );
}

/** 1 dòng phiên bản giá: nhãn nguồn + tên file đầy đủ (xuống dòng) + ngày import nhỏ. */
function BatchLine({
  prefix,
  file,
  at,
  accent,
}: {
  prefix: string;
  file: string;
  at: string | null;
  accent?: boolean;
}) {
  return (
    <span className={"block leading-tight " + (accent ? "text-rose-600" : "")}>
      <span className="font-medium">{prefix}:</span> {file}
      {at ? <span className="block text-[10px] text-zinc-400">{fmtDateTime(at)}</span> : null}
    </span>
  );
}

function StatusBadge({ status }: { status: ReconStatus }) {
  const map: Record<ReconStatus, { cls: string; label: string }> = {
    MATCHED: { cls: "bg-green-100 text-green-700", label: "Khớp" },
    MISMATCH: { cls: "bg-red-100 text-red-700", label: "Lệch" },
    MISSING_PRICE: { cls: "bg-zinc-200 text-zinc-600", label: "Thiếu giá" },
    NO_PAYMENT: { cls: "bg-zinc-200 text-zinc-600", label: "Chưa TT" },
  };
  const s = map[status];
  return (
    <span className={`rounded px-1.5 py-0.5 text-[11px] font-medium ${s.cls}`}>{s.label}</span>
  );
}

function lineKey(orderId: string, l: SaleReportLine): string {
  return `${orderId}|${l.packageId ?? ""}|${l.shippingSeq ?? ""}|${l.sku ?? ""}`;
}

/**
 * Bảng phẳng: 1 dòng = 1 line-item. Trái ghim định danh, giữa các trường KHÔNG đối chiếu, phải khối
 * "Đối soát" — mỗi dòng SO LE [report]→[tự tính] PER-LINE (Base/Ship/Tax/Tổng); Chênh lệch + trạng
 * thái là cấp ORDER (hiện ở dòng đầu mỗi order). Dòng cùng order tô nền xen kẽ.
 */
export function SaleReportRecordsTable({
  orders,
  reconByLine,
  reconByOrder,
  scrollRef,
  totals,
  hideStatusColumn = false,
}: {
  orders: readonly SaleReportOrder[];
  /** "order|package|seq|sku" → kết quả đối soát dòng (base/ship/tổng tự tính). */
  reconByLine?: ReadonlyMap<string, LineRecon>;
  /** order_id → kết quả order-level (chênh lệch + trạng thái). */
  reconByOrder?: ReadonlyMap<string, OrderRecon>;
  /** Vùng cuộn của bảng — để trang cha reset về đầu khi đổi trang (Trước/Sau). */
  scrollRef?: RefObject<HTMLDivElement | null>;
  /** Tổng cộng (đối soát toàn bộ job) từ API. */
  totals?:
    | {
        buyerPaidSelfTotal: number | null;
        buyerPaidActualTotal: number | null;
        diffTotal: number | null;
        sellerPaidSystemTotal: number | null;
        tierDiffT6T0Total: number | null;
      }
    | undefined;
  /**
   * Ẩn cột "Đối soát" (badge Khớp/Lệch). Dùng cho tab xem chênh lệch giá theo tier — đó là số
   * what-if khi đổi tier nên trạng thái đối soát không có ý nghĩa.
   */
  hideStatusColumn?: boolean;
}) {
  const rows = orders.flatMap((order, orderIndex) =>
    order.lineItems.map((line, lineIndex) => ({ order, line, orderIndex, lineIndex })),
  );
  const showRecon = reconByLine !== undefined;

  // Tính tổng cộng hiển thị (ưu tiên grand totals từ API, fallback tính tổng của trang đang xem)
  const finalTotals = useMemo(() => {
    let self = totals?.buyerPaidSelfTotal ?? null;
    let actual = totals?.buyerPaidActualTotal ?? null;
    let diff = totals?.diffTotal ?? null;
    let sellerPaidSystem = totals?.sellerPaidSystemTotal ?? null;

    if (self === null) {
      let pageSelf = 0;
      let pageActual = 0;
      let pageDiff = 0;
      let pageReport = 0;
      if (orders && reconByOrder) {
        for (const order of orders) {
          const orderRecon = reconByOrder.get(order.orderId);
          if (orderRecon) {
            pageReport += orderRecon.sellerPaidSystem ?? 0;
            if (orderRecon.buyerPaidActual !== null) {
              pageSelf += orderRecon.buyerPaidSelf ?? 0;
              pageActual += orderRecon.buyerPaidActual ?? 0;
              // Tổng CÓ DẤU = Σ diff (= tổng tính − tổng payment); giữ dấu để bù trừ đúng.
              pageDiff += orderRecon.diff ?? 0;
            }
          }
        }
      }
      self = pageSelf;
      actual = pageActual;
      diff = pageDiff;
      sellerPaidSystem = pageReport;
    } else if (sellerPaidSystem === null && orders && reconByOrder) {
      let pageReport = 0;
      for (const order of orders) {
        const orderRecon = reconByOrder.get(order.orderId);
        if (orderRecon) {
          pageReport += orderRecon.sellerPaidSystem ?? 0;
        }
      }
      sellerPaidSystem = pageReport;
    }

    // Lệch T6-T0: ưu tiên grand total từ API (cả report, theo bộ lọc); fallback cộng line trang hiện
    // tại (luồng tính trực tiếp chưa có grand total).
    let t6t0Diff: number | null = totals?.tierDiffT6T0Total ?? null;
    if (t6t0Diff === null && reconByLine) {
      for (const line of reconByLine.values()) {
        if (line.tierDiffT6T0 !== null && line.tierDiffT6T0 !== undefined) {
          t6t0Diff = (t6t0Diff ?? 0) + line.tierDiffT6T0;
        }
      }
    }

    return {
      buyerPaidSelfTotal: self,
      buyerPaidActualTotal: actual,
      diffTotal: diff,
      sellerPaidSystemTotal: sellerPaidSystem,
      t6t0DiffTotal: t6t0Diff,
    };
  }, [totals, orders, reconByOrder, reconByLine]);

  return (
    <div ref={scrollRef} className="max-h-[70vh] overflow-auto rounded-md border border-zinc-200">
      <table className="w-max border-separate border-spacing-0 text-xs">
        <thead>
          <tr style={{ height: 36 }}>
            {PINNED.map((c, i) => (
              <th key={c.key} style={pinnedHeadStyle(i)} className={HEADER_TH}>
                {c.label}
              </th>
            ))}
            {SCROLL.map((c) => (
              <th
                key={c.key}
                style={{ position: "sticky", top: 0, zIndex: 20 }}
                className={HEADER_TH}
              >
                {c.label}
              </th>
            ))}
            {showRecon ? (
              <>
                {PAIR_COLUMNS.map((c) => (
                  <th
                    key={c.key}
                    style={{ position: "sticky", top: 0, zIndex: 20 }}
                    className={
                      c.diff
                        ? HEADER_TH_DIFF
                        : c.blue
                          ? HEADER_TH_BLUE
                          : c.report
                            ? HEADER_TH_REPORT
                            : HEADER_TH_CALC
                    }
                  >
                    {c.label}
                  </th>
                ))}
                <th style={{ position: "sticky", top: 0, zIndex: 20 }} className={HEADER_TH_REPORT}>
                  ProActive (tính)
                </th>
                <th style={{ position: "sticky", top: 0, zIndex: 20 }} className={HEADER_TH_BLUE}>
                  Tổng Buyer Paid (tính)
                </th>
                <th style={{ position: "sticky", top: 0, zIndex: 20 }} className={HEADER_TH_BLUE}>
                  Tổng Buyer Paid (report)
                </th>
                <th style={{ position: "sticky", top: 0, zIndex: 20 }} className={HEADER_TH_BLUE}>
                  Buyer Paid thực tế
                </th>
                <th style={{ position: "sticky", top: 0, zIndex: 20 }} className={HEADER_TH_DIFF}>
                  Chênh lệch tự tính - thực tế
                </th>
                {hideStatusColumn ? null : (
                  <th style={{ position: "sticky", top: 0, zIndex: 20 }} className={HEADER_TH_CALC}>
                    Đối soát
                  </th>
                )}
                <th style={{ position: "sticky", top: 0, zIndex: 20 }} className={HEADER_TH_CALC}>
                  Ghi chú
                </th>
              </>
            ) : null}
          </tr>
          {showRecon ? (
            <tr className="bg-yellow-100 font-bold border-b border-zinc-300 text-zinc-900">
              {PINNED.map((c, i) => (
                <td
                  key={`total-${c.key}`}
                  style={{
                    position: "sticky",
                    left: PINNED_LEFT[i],
                    top: 36,
                    zIndex: 30,
                    minWidth: PINNED[i]?.width,
                    width: PINNED[i]?.width,
                  }}
                  className={cellCls("bg-yellow-100 font-bold text-zinc-900")}
                >
                  {i === 0 ? "TỔNG CỘNG" : ""}
                </td>
              ))}
              {SCROLL.map((c) => (
                <td
                  key={`total-${c.key}`}
                  style={{ position: "sticky", top: 36, zIndex: 20 }}
                  className={cellCls("bg-yellow-100 font-bold text-zinc-900")}
                >
                  {c.key === "buyer_paid" ? fmtNum(finalTotals.sellerPaidSystemTotal) : ""}
                </td>
              ))}
              {PAIR_COLUMNS.map((c) => (
                <td
                  key={`total-${c.key}`}
                  style={{ position: "sticky", top: 36, zIndex: 20 }}
                  className={cellCls("bg-yellow-100 font-bold text-zinc-900")}
                >
                  {c.key === "buyer_sf"
                    ? fmtNum(finalTotals.buyerPaidSelfTotal)
                    : c.key === "total_rp"
                      ? fmtNum(finalTotals.sellerPaidSystemTotal)
                      : c.key === "t6_t0_diff"
                        ? fmtNum(finalTotals.t6t0DiffTotal)
                        : ""}
                </td>
              ))}
              <td
                style={{ position: "sticky", top: 36, zIndex: 20 }}
                className={cellCls("bg-yellow-100 font-bold text-zinc-900")}
              >
                {""}
              </td>
              <td
                style={{ position: "sticky", top: 36, zIndex: 20 }}
                className={cellCls("bg-yellow-100 font-bold text-zinc-900")}
              >
                {fmtNum(finalTotals.buyerPaidSelfTotal)}
              </td>
              <td
                style={{ position: "sticky", top: 36, zIndex: 20 }}
                className={cellCls("bg-yellow-100 font-bold text-zinc-900")}
              >
                {fmtNum(finalTotals.sellerPaidSystemTotal)}
              </td>
              <td
                style={{ position: "sticky", top: 36, zIndex: 20 }}
                className={cellCls("bg-yellow-100 font-bold text-zinc-900")}
              >
                {fmtNum(finalTotals.buyerPaidActualTotal)}
              </td>
              <td
                style={{ position: "sticky", top: 36, zIndex: 20 }}
                className={cellCls("bg-yellow-100 font-bold text-zinc-900")}
              >
                {diffCell(finalTotals.diffTotal)}
              </td>
              {hideStatusColumn ? null : (
                <td
                  style={{ position: "sticky", top: 36, zIndex: 20 }}
                  className={cellCls("bg-yellow-100 font-bold text-zinc-900")}
                >
                  {""}
                </td>
              )}
              <td
                style={{ position: "sticky", top: 36, zIndex: 20 }}
                className={cellCls("bg-yellow-100 font-bold text-zinc-900")}
              >
                {""}
              </td>
            </tr>
          ) : null}
        </thead>
        <tbody>
          {rows.map((r) => {
            const bg = r.orderIndex % 2 === 0 ? "bg-white" : "bg-amber-50";
            const lineRecon = reconByLine?.get(lineKey(r.order.orderId, r.line));
            const orderRecon = reconByOrder?.get(r.order.orderId);
            // Chênh lệch + trạng thái là cấp order → chỉ hiện ở dòng ĐẦU mỗi order.
            const firstLine = r.lineIndex === 0;
            return (
              <tr
                key={`${r.order.orderId}-${r.line.packageId}-${r.line.shippingSeq}-${r.lineIndex}`}
              >
                {PINNED.map((c, i) => (
                  <td
                    key={c.key}
                    style={pinnedCellStyle(i)}
                    className={cellCls(bg, c.mono, c.wrap)}
                  >
                    {c.get(r.order, r.line, orderRecon) ?? "—"}
                  </td>
                ))}
                {SCROLL.map((c) => (
                  <td key={c.key} className={cellCls(bg, c.mono, c.wrap)}>
                    {c.get(r.order, r.line, orderRecon) ?? "—"}
                  </td>
                ))}
                {showRecon ? (
                  <>
                    {PAIR_COLUMNS.map((c) => (
                      <td
                        key={c.key}
                        className={
                          c.diff
                            ? cellCls("bg-red-100")
                            : c.blue
                              ? cellCls("bg-sky-100")
                              : cellCls(bg) + (c.report ? " bg-emerald-50/50" : " bg-amber-50/50")
                        }
                      >
                        {c.get(r.line, lineRecon, orderRecon, firstLine)}
                      </td>
                    ))}
                    <td className={cellCls(bg) + " bg-emerald-50/50"}>
                      {editedCell(lineRecon?.scanFee, lineRecon?.scanEdited)}
                    </td>
                    <td className={cellCls("bg-sky-100")}>
                      {firstLine ? fmtNum(orderRecon?.buyerPaidSelf) : ""}
                    </td>
                    <td className={cellCls("bg-sky-100")}>
                      {firstLine ? fmtNum(orderRecon?.sellerPaidSystem) : ""}
                    </td>
                    <td className={cellCls("bg-sky-100")}>
                      {firstLine ? fmtNum(orderRecon?.buyerPaidActual) : ""}
                    </td>
                    <td className={cellCls("bg-red-100")}>
                      {firstLine ? diffCell(orderRecon?.diff ?? null) : ""}
                    </td>
                    {hideStatusColumn ? null : (
                      <td className={cellCls(bg) + " bg-amber-50/50"}>
                        {firstLine ? (
                          orderRecon ? (
                            <StatusBadge status={displayStatus(orderRecon)} />
                          ) : (
                            "—"
                          )
                        ) : (
                          ""
                        )}
                      </td>
                    )}
                    <td className={cellCls(bg) + " bg-amber-50/50"}>
                      {firstLine ? (orderRecon?.note ?? "—") : ""}
                    </td>
                  </>
                ) : null}
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}

function cellCls(bg: string, mono?: boolean, wrap?: boolean): string {
  // Cột wrap (tên sản phẩm): xuống dòng đầy đủ, KHÔNG clamp → hàng tự cao theo nội dung, không cắt
  // chữ. Cột ghim sticky cùng hàng tự giãn theo (align-top) nên không lệch.
  return (
    "border-r border-b border-zinc-100 px-2 py-1.5 align-top text-zinc-700 " +
    (wrap ? "whitespace-normal break-words " : "whitespace-nowrap ") +
    bg +
    (mono ? " font-mono" : "")
  );
}

function pinnedHeadStyle(i: number): CSSProperties {
  return {
    position: "sticky",
    left: PINNED_LEFT[i],
    top: 0,
    zIndex: 30,
    minWidth: PINNED[i]?.width,
    width: PINNED[i]?.width,
  };
}

function pinnedCellStyle(i: number): CSSProperties {
  return {
    position: "sticky",
    left: PINNED_LEFT[i],
    zIndex: 10,
    minWidth: PINNED[i]?.width,
    width: PINNED[i]?.width,
  };
}

/** LocalDateTime (không TZ) → hiển thị nguyên văn, không convert. */
function fmtDateTime(s: string | null): string {
  if (!s) {
    return "—";
  }
  return s
    .replace("T", " ")
    .replace(/\.\d+$/, "")
    .slice(0, 19);
}

/**
 * Ô cột Lệch: hiển thị chênh lệch CÓ DẤU (+/− theo fmtNum) để biết lệch hướng nào; tô ĐỎ khi khác 0;
 * 0.00 (|v|<0.005) hoặc null → bình thường ("—"). Giữ dấu để tổng = tổng tính − tổng payment.
 */
function diffCell(v: number | null): ReactNode {
  if (v == null) {
    return "—";
  }
  const s = fmtNum(v);
  return Math.abs(v) < 0.005 ? s : <span className="font-medium text-red-600">{s}</span>;
}

/** Ô số tự tính: nếu field đã sửa tay (import file sửa đối soát) thì kèm icon ✎ + tô xanh. */
function editedCell(value: number | null | undefined, edited: boolean | undefined): ReactNode {
  if (!edited) {
    return fmtNum(value);
  }
  return (
    <span title="Đã sửa tay (import file sửa đối soát)" className="font-medium text-sky-700">
      ✎ {fmtNum(value)}
    </span>
  );
}

/**
 * Base report của 1 dòng = BUYER_COST (giá PER-UNIT) × qty → cùng cơ sở với "Base (tính)" (đã ×qty).
 * Trả null khi report không có base (hiển thị "—").
 */
function baseReport(l: SaleReportLine): number | null {
  return l.systemBaseCost == null ? null : l.systemBaseCost * (l.qty ?? 1);
}

/**
 * Base THUẦN (không gồm phí in) = tổng base tính (baseLine) − phí in (printSelf). Dòng đối soát cũ
 * (trước khi lưu print_self) → printSelf null → coi như 0 (base thuần = tổng, không vỡ hiển thị).
 */
function basePure(r: LineRecon | undefined): number | null {
  return r?.baseLine == null ? null : r.baseLine - (r.printSelf ?? 0);
}

/**
 * VAT tính (phần thuế theo công thức, KHÔNG gồm tax nhập khẩu Spire/Helia) = taxSelf − phụ phí. taxSelf
 * null → null; phụ phí null (dòng không thuộc xưởng phụ phí / trước khi có cột) → coi như 0.
 */
function vatSelf(r: LineRecon | undefined): number | null {
  return r?.taxSelf == null ? null : r.taxSelf - (r.taxSurcharge ?? 0);
}

/**
 * Chênh lệch 1 component = self − system. Trả null khi thiếu self/system (report không cung cấp) →
 * hiển thị "—", khớp với BE (component đó không bị đối soát chặt).
 */
function compDiff(
  self: number | null | undefined,
  system: number | null | undefined,
): number | null {
  if (self == null || system == null) {
    return null;
  }
  return self - system;
}

function displayStatus(orderRecon: OrderRecon): ReconStatus {
  if (orderRecon.status === "MISSING_PRICE") {
    return orderRecon.status;
  }
  // Đơn seller-paid-only (state=not processed & buyer_paid=0): đối soát theo seller_paid vs payment,
  // KHÔNG có buyer_paid_actual theo nghĩa thường → tin status backend, không ép "Chưa TT".
  if (orderRecon.sellerPaidOnly) {
    return orderRecon.status;
  }
  return orderRecon.buyerPaidActual == null ? "NO_PAYMENT" : orderRecon.status;
}

/**
 * Định dạng số tiền 2 chữ số (handbook §1.8). KHÔNG dùng String(n): các diff tính ở FE
 * (vd buyerPaidSelf - buyerPaidActual) sinh nhiễu float như -0.010000000000001563 → phải làm tròn
 * hiển thị để khớp giá trị BE đã scale2.
 */
function fmtNum(n: number | null | undefined): string {
  return n == null
    ? "—"
    : n.toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}
