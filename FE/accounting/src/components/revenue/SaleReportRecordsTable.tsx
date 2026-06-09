"use client";

import type { CSSProperties, ReactNode } from "react";
import type {
  SaleReportLine,
  SaleReportOrder,
} from "@/features/revenue/schemas/sale-report-import-schema";

interface Col {
  key: string;
  label: string;
  get: (o: SaleReportOrder, l: SaleReportLine) => ReactNode;
  mono?: boolean;
  /** Cho phép xuống dòng (kẹp 2 dòng) thay vì giữ 1 dòng — dùng cho cột chữ dài (product). */
  wrap?: boolean;
}

interface PinnedCol extends Col {
  width: number;
}

/** Cột ghim cứng bên trái (định danh cần thấy khi cuộn ngang). */
const PINNED: PinnedCol[] = [
  { key: "order_id", label: "Order ID", width: 165, mono: true, get: (o) => o.orderId },
  { key: "package_id", label: "Package", width: 110, get: (_o, l) => l.packageId },
  { key: "seller_id", label: "Seller ID", width: 90, get: (o) => o.sellerId },
  { key: "product_name", label: "Product", width: 200, wrap: true, get: (_o, l) => l.productName },
  { key: "sku", label: "SKU", width: 175, mono: true, get: (_o, l) => l.sku },
  { key: "partner_name", label: "Partner", width: 140, get: (o) => o.partnerName },
];
// Offset trái luỹ kế để sticky nhiều cột (box-border nên width = full box).
const PINNED_LEFT: number[] = PINNED.map((_, i) =>
  PINNED.slice(0, i).reduce((sum, c) => sum + c.width, 0),
);

/** Cột còn lại — cuộn ngang, tự co theo nội dung (whitespace-nowrap). */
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
  { key: "seller_paid", label: "Seller paid", get: (_o, l) => fmtNum(l.sellerPaid) },
  { key: "system_base_cost", label: "Base cost", get: (_o, l) => fmtNum(l.systemBaseCost) },
  { key: "system_shipping_fee", label: "Ship fee", get: (_o, l) => fmtNum(l.systemShippingFee) },
  { key: "system_tax", label: "Tax", get: (_o, l) => fmtNum(l.systemTax) },
  { key: "buyer_paid", label: "Buyer paid", get: (_o, l) => fmtNum(l.buyerPaid) },
  { key: "refund_amount", label: "Refund", get: (_o, l) => fmtNum(l.refundAmount) },
  { key: "payment_date", label: "Payment date", get: (_o, l) => fmtDateTime(l.paymentDate) },
  { key: "order_date", label: "Order date", get: (_o, l) => fmtDateTime(l.orderDate) },
  { key: "tracking_code", label: "Tracking", mono: true, get: (_o, l) => l.trackingCode },
];

const HEADER_TH =
  "border-r border-b border-zinc-300 bg-zinc-100 px-2 py-2 text-left font-semibold whitespace-nowrap";

/**
 * Bảng phẳng giống xem DB: 1 dòng = 1 line-item (kèm field cấp order). Ghim cứng cột định danh bên
 * trái, cuộn cả dọc lẫn ngang; dòng cùng order tô nền xen kẽ để dễ nhận nhóm.
 */
export function SaleReportRecordsTable({ orders }: { orders: readonly SaleReportOrder[] }) {
  const rows = orders.flatMap((order, orderIndex) =>
    order.lineItems.map((line, lineIndex) => ({ order, line, orderIndex, lineIndex })),
  );

  return (
    <div className="max-h-[70vh] overflow-auto rounded-md border border-zinc-200">
      <table className="w-max border-separate border-spacing-0 text-xs">
        <thead>
          <tr>
            {PINNED.map((c, i) => (
              <th key={c.key} style={pinnedHeadStyle(i)} className={HEADER_TH}>
                {c.label}
              </th>
            ))}
            {SCROLL.map((c) => (
              <th key={c.key} style={{ position: "sticky", top: 0, zIndex: 20 }} className={HEADER_TH}>
                {c.label}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.map((r) => {
            // Nền đặc xen kẽ theo order (cột ghim cần nền đặc để che nội dung cuộn dưới).
            const bg = r.orderIndex % 2 === 0 ? "bg-white" : "bg-amber-50";
            return (
              <tr key={`${r.order.orderId}-${r.line.packageId}-${r.line.shippingSeq}-${r.lineIndex}`}>
                {PINNED.map((c, i) => (
                  <td key={c.key} style={pinnedCellStyle(i)} className={cellCls(bg, c.mono, c.wrap)}>
                    {c.get(r.order, r.line) ?? "—"}
                  </td>
                ))}
                {SCROLL.map((c) => (
                  <td key={c.key} className={cellCls(bg, c.mono, c.wrap)}>
                    {c.get(r.order, r.line) ?? "—"}
                  </td>
                ))}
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
    "border-r border-b border-zinc-100 px-2 py-1.5 align-top text-zinc-700 " +
    (wrap ? "whitespace-normal break-words line-clamp-2 " : "whitespace-nowrap ") +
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

/** LocalDateTime (không TZ, vd "2026-06-05T00:00:15") → hiển thị nguyên văn, không convert. */
function fmtDateTime(s: string | null): string {
  if (!s) {
    return "—";
  }
  return s.replace("T", " ").replace(/\.\d+$/, "").slice(0, 19);
}

function fmtNum(n: number | null | undefined): string {
  return n == null ? "—" : String(n);
}
