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
  get: (o: SaleReportOrder, l: SaleReportLine, orderRecon?: OrderRecon) => ReactNode;
  mono?: boolean;
  wrap?: boolean;
}

interface PinnedCol extends Col {
  width: number;
}

/** Cột ghim cứng bên trái (định danh cần thấy khi cuộn ngang). */
const PINNED: PinnedCol[] = [
  {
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

/** Cột KHÔNG cần đối chiếu — dồn về 1 bên (cuộn ngang). */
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
  "border-r border-b border-zinc-200 bg-slate-100 px-2 py-2 text-left font-bold text-slate-800 shadow-2xs whitespace-nowrap";
const HEADER_TH_REPORT =
  "border-r border-b border-emerald-200 bg-emerald-100 px-2 py-2 text-left font-bold text-emerald-900 shadow-2xs whitespace-nowrap";
const HEADER_TH_CALC =
  "border-r border-b border-amber-200 bg-amber-100 px-2 py-2 text-left font-bold text-amber-900 shadow-2xs whitespace-nowrap";
const HEADER_TH_DIFF =
  "border-r border-b border-red-200 bg-red-100 px-2 py-2 text-left font-bold text-red-900 shadow-2xs whitespace-nowrap";
const HEADER_TH_BLUE =
  "border-r border-b border-sky-200 bg-sky-100 px-2 py-2 text-left font-bold text-sky-900 shadow-2xs whitespace-nowrap";

interface PairCol {
  key: string;
  label: string;
  report: boolean;
  diff?: boolean;
  blue?: boolean;
  get: (
    l: SaleReportLine,
    lr: LineRecon | undefined,
    orderRecon?: OrderRecon,
    firstLine?: boolean,
  ) => ReactNode;
}

const PAIR_COLUMNS: PairCol[] = [
  { key: "base_pure_sf", label: "Base (tính)", report: false, get: (_l, r) => fmtNum(basePure(r)) },
  { key: "print_sf", label: "Phí in (tính)", report: false, get: (_l, r) => fmtNum(r?.printSelf) },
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
    // Ưu tiên discount đang áp của bản đối soát (đã gồm số kế toán sửa tay); chưa có bản đối soát
    // thì mới rơi về số gốc của report — đọc thẳng report thì số vừa sửa không bao giờ hiện.
    get: (l, r) => editedCell(r?.discountSelf ?? l.discount, r?.discountEdited),
  },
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
  {
    key: "t6_t0_diff",
    label: "Lệch T6 - T0",
    report: false,
    get: (_l, r) => (r?.tierDiffT6T0 != null ? fmtNum(r.tierDiffT6T0) : "—"),
  },
  { key: "price_ver", label: "Phiên bản giá", report: false, get: (_l, r) => priceVersion(r) },
];

function priceVersion(r: LineRecon | undefined): ReactNode {
  if (!r) {
    return "—";
  }
  const fx = r.factoryBatchFile;
  const km = r.promotionBatchFile;
  if (!fx && !km) {
    return "—";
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
    <span className={"block leading-tight " + (accent ? "text-rose-600 font-medium" : "")}>
      <span className="font-semibold">{prefix}:</span> {file}
      {at ? <span className="block text-[10px] text-zinc-400">{fmtDateTime(at)}</span> : null}
    </span>
  );
}

function StatusBadge({ status }: { status: ReconStatus }) {
  const map: Record<ReconStatus, { cls: string; label: string }> = {
    MATCHED: { cls: "bg-emerald-100 text-emerald-800 border border-emerald-200", label: "Khớp" },
    MISMATCH: { cls: "bg-red-100 text-red-800 border border-red-200", label: "Lệch" },
    MISSING_PRICE: { cls: "bg-zinc-100 text-zinc-700 border border-zinc-200", label: "Thiếu giá" },
    NO_PAYMENT: { cls: "bg-zinc-100 text-zinc-700 border border-zinc-200", label: "Chưa TT" },
  };
  const s = map[status];
  return (
    <span className={`rounded px-2 py-0.5 text-[11px] font-semibold ${s.cls}`}>{s.label}</span>
  );
}

function lineKey(orderId: string, l: SaleReportLine): string {
  return `${orderId}|${l.packageId ?? ""}|${l.shippingSeq ?? ""}|${l.sku ?? ""}`;
}

export function SaleReportRecordsTable({
  orders,
  reconByLine,
  reconByOrder,
  scrollRef,
  totals,
  hideStatusColumn = false,
}: {
  orders: readonly SaleReportOrder[];
  reconByLine?: ReadonlyMap<string, LineRecon>;
  reconByOrder?: ReadonlyMap<string, OrderRecon>;
  scrollRef?: RefObject<HTMLDivElement | null>;
  totals?:
    | {
        buyerPaidSelfTotal: number | null;
        buyerPaidActualTotal: number | null;
        diffTotal: number | null;
        sellerPaidSystemTotal: number | null;
        tierDiffT6T0Total: number | null;
      }
    | undefined;
  hideStatusColumn?: boolean;
}) {
  const rows = orders.flatMap((order, orderIndex) =>
    order.lineItems.map((line, lineIndex) => ({ order, line, orderIndex, lineIndex })),
  );
  const showRecon = reconByLine !== undefined;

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
    <div ref={scrollRef} className="max-h-[72vh] overflow-auto rounded-xl border border-zinc-200/80 bg-white shadow-xs">
      <table className="w-max border-separate border-spacing-0 text-xs">
        <colgroup>
          {PINNED.map((c) => (
            <col key={c.key} style={{ width: c.width, minWidth: c.width }} />
          ))}
        </colgroup>
        <thead>
          <tr style={{ height: 38 }}>
            {PINNED.map((c, i) => {
              const isLastPinned = i === PINNED.length - 1;
              return (
                <th
                  key={c.key}
                  style={pinnedHeadStyle(i)}
                  className={
                    HEADER_TH + (isLastPinned ? " border-r-2 border-r-slate-300" : "")
                  }
                >
                  {c.label}
                </th>
              );
            })}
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
                {PAIR_COLUMNS.map((c, i) => (
                  <th
                    key={c.key}
                    style={{ position: "sticky", top: 0, zIndex: 20 }}
                    className={
                      (i === 0 ? "border-l-2 border-l-slate-300 " : "") +
                      (c.diff
                        ? HEADER_TH_DIFF
                        : c.blue
                          ? HEADER_TH_BLUE
                          : c.report
                            ? HEADER_TH_REPORT
                            : HEADER_TH_CALC)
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

          {/* Hàng TỔNG CỘNG đặt ngay dưới Header (Top Sticky Row 2) */}
          {showRecon ? (
            <tr className="bg-amber-100 font-bold border-b border-zinc-300 text-slate-900">
              {PINNED.map((c, i) => {
                const isLastPinned = i === PINNED.length - 1;
                return (
                  <td
                    key={`total-${c.key}`}
                    style={{
                      position: "sticky",
                      left: PINNED_LEFT[i],
                      top: 38,
                      zIndex: 30,
                      minWidth: PINNED[i]?.width,
                      width: PINNED[i]?.width,
                    }}
                    className={
                      cellCls("bg-amber-100 font-bold text-slate-900") +
                      (isLastPinned ? " border-r-2 border-r-slate-300" : "")
                    }
                  >
                    {i === 0 ? "TỔNG CỘNG" : ""}
                  </td>
                );
              })}
              {SCROLL.map((c) => (
                <td
                  key={`total-${c.key}`}
                  style={{ position: "sticky", top: 38, zIndex: 20 }}
                  className={cellCls("bg-amber-100 font-bold text-slate-900")}
                >
                  {c.key === "buyer_paid" ? fmtNum(finalTotals.sellerPaidSystemTotal) : ""}
                </td>
              ))}
              {PAIR_COLUMNS.map((c, i) => (
                <td
                  key={`total-${c.key}`}
                  style={{ position: "sticky", top: 38, zIndex: 20 }}
                  className={
                    cellCls("bg-amber-100 font-bold text-slate-900") +
                    (i === 0 ? " border-l-2 border-l-slate-300" : "")
                  }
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
                style={{ position: "sticky", top: 38, zIndex: 20 }}
                className={cellCls("bg-amber-100 font-bold text-slate-900")}
              >
                {""}
              </td>
              <td
                style={{ position: "sticky", top: 38, zIndex: 20 }}
                className={cellCls("bg-amber-100 font-bold text-slate-900")}
              >
                {fmtNum(finalTotals.buyerPaidSelfTotal)}
              </td>
              <td
                style={{ position: "sticky", top: 38, zIndex: 20 }}
                className={cellCls("bg-amber-100 font-bold text-slate-900")}
              >
                {fmtNum(finalTotals.sellerPaidSystemTotal)}
              </td>
              <td
                style={{ position: "sticky", top: 38, zIndex: 20 }}
                className={cellCls("bg-amber-100 font-bold text-slate-900")}
              >
                {fmtNum(finalTotals.buyerPaidActualTotal)}
              </td>
              <td
                style={{ position: "sticky", top: 38, zIndex: 20 }}
                className={cellCls("bg-amber-100 font-bold text-slate-900")}
              >
                {diffCell(finalTotals.diffTotal)}
              </td>
              {hideStatusColumn ? null : (
                <td
                  style={{ position: "sticky", top: 38, zIndex: 20 }}
                  className={cellCls("bg-amber-100 font-bold text-slate-900")}
                >
                  {""}
                </td>
              )}
              <td
                style={{ position: "sticky", top: 38, zIndex: 20 }}
                className={cellCls("bg-amber-100 font-bold text-slate-900")}
              >
                {""}
              </td>
            </tr>
          ) : null}
        </thead>
        <tbody className="divide-y divide-zinc-100">
          {rows.map((r) => {
            const isEven = r.orderIndex % 2 === 0;
            const pinnedBg = isEven ? "bg-white" : "bg-amber-50";
            const scrollBg = isEven ? "bg-white" : "bg-amber-50/40";
            const lineRecon = reconByLine?.get(lineKey(r.order.orderId, r.line));
            const orderRecon = reconByOrder?.get(r.order.orderId);
            const firstLine = r.lineIndex === 0;
            return (
              <tr
                key={`${r.order.orderId}-${r.line.packageId}-${r.line.shippingSeq}-${r.lineIndex}`}
                className="hover:bg-orange-50/60 transition-colors"
              >
                {PINNED.map((c, i) => {
                  const isLastPinned = i === PINNED.length - 1;
                  return (
                    <td
                      key={c.key}
                      style={pinnedCellStyle(i)}
                      className={
                        cellCls(pinnedBg, c.mono, c.wrap) +
                        (isLastPinned ? " border-r-2 border-r-slate-300" : "")
                      }
                    >
                      {c.get(r.order, r.line, orderRecon) ?? "—"}
                    </td>
                  );
                })}
                {SCROLL.map((c) => (
                  <td key={c.key} className={cellCls(scrollBg, c.mono, c.wrap)}>
                    {c.get(r.order, r.line, orderRecon) ?? "—"}
                  </td>
                ))}
                {showRecon ? (
                  <>
                    {PAIR_COLUMNS.map((c, i) => (
                      <td
                        key={c.key}
                        className={
                          (i === 0 ? "border-l-2 border-l-slate-300 " : "") +
                          (c.diff
                            ? cellCls("bg-red-50/80 font-mono")
                            : c.blue
                              ? cellCls("bg-sky-50/80 font-mono")
                              : cellCls(scrollBg) + (c.report ? " bg-emerald-50/40 font-mono" : " bg-amber-50/40 font-mono"))
                        }
                      >
                        {c.get(r.line, lineRecon, orderRecon, firstLine)}
                      </td>
                    ))}
                    <td className={cellCls(scrollBg) + " bg-emerald-50/40 font-mono"}>
                      {editedCell(lineRecon?.scanFee, lineRecon?.scanEdited)}
                    </td>
                    <td className={cellCls("bg-sky-50/80 font-mono font-semibold text-slate-900")}>
                      {firstLine ? fmtNum(orderRecon?.buyerPaidSelf) : ""}
                    </td>
                    <td className={cellCls("bg-sky-50/80 font-mono font-semibold text-slate-900")}>
                      {firstLine ? fmtNum(orderRecon?.sellerPaidSystem) : ""}
                    </td>
                    <td className={cellCls("bg-sky-50/80 font-mono font-semibold text-slate-900")}>
                      {firstLine ? fmtNum(orderRecon?.buyerPaidActual) : ""}
                    </td>
                    <td className={cellCls("bg-red-50/80 font-mono font-bold")}>
                      {firstLine ? diffCell(orderRecon?.diff ?? null) : ""}
                    </td>
                    {hideStatusColumn ? null : (
                      <td className={cellCls(scrollBg) + " bg-amber-50/40"}>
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
                    <td className={cellCls(scrollBg) + " bg-amber-50/40 text-xs text-zinc-600"}>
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
  return (
    "border-r border-b border-zinc-200 px-2.5 py-2 align-top text-xs text-zinc-800 " +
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
    zIndex: 40,
    minWidth: PINNED[i]?.width,
    width: PINNED[i]?.width,
  };
}

function pinnedCellStyle(i: number): CSSProperties {
  return {
    position: "sticky",
    left: PINNED_LEFT[i],
    zIndex: 20,
    minWidth: PINNED[i]?.width,
    width: PINNED[i]?.width,
  };
}

function fmtDateTime(s: string | null): string {
  if (!s) {
    return "—";
  }
  return s
    .replace("T", " ")
    .replace(/\.\d+$/, "")
    .slice(0, 19);
}

function diffCell(v: number | null): ReactNode {
  if (v == null) {
    return "—";
  }
  const s = fmtNum(v);
  return Math.abs(v) < 0.005 ? s : <span className="font-bold text-red-600">{s}</span>;
}

function editedCell(value: number | null | undefined, edited: boolean | undefined): ReactNode {
  if (!edited) {
    return fmtNum(value);
  }
  return (
    <span title="Đã sửa tay (import file sửa đối soát)" className="font-semibold text-sky-700">
      ✎ {fmtNum(value)}
    </span>
  );
}

function baseReport(l: SaleReportLine): number | null {
  return l.systemBaseCost == null ? null : l.systemBaseCost * (l.qty ?? 1);
}

function basePure(r: LineRecon | undefined): number | null {
  return r?.baseLine == null ? null : r.baseLine - (r.printSelf ?? 0);
}

function vatSelf(r: LineRecon | undefined): number | null {
  return r?.taxSelf == null ? null : r.taxSelf - (r.taxSurcharge ?? 0);
}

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
  if (orderRecon.sellerPaidOnly) {
    return orderRecon.status;
  }
  return orderRecon.buyerPaidActual == null ? "NO_PAYMENT" : orderRecon.status;
}

function fmtNum(n: number | null | undefined): string {
  if (n == null) return "—";
  return n.toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}
