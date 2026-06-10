"use client";

import type { CSSProperties, ReactNode } from "react";
import type { OrderRecon, ReconStatus } from "@/features/revenue/schemas/reconciliation-schema";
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

/**
 * Cột KHÔNG cần đối chiếu — dồn về 1 bên (cuộn ngang). Đã tách 4 trường đối chiếu (seller paid /
 * base / ship / tax) sang khối "Đối soát" bên phải để so le với số mình tự tính.
 */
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
  { key: "buyer_paid", label: "Buyer paid", get: (_o, l) => fmtNum(l.buyerPaid) },
  { key: "refund_amount", label: "Refund", get: (_o, l) => fmtNum(l.refundAmount) },
  { key: "payment_date", label: "Payment date", get: (_o, l) => fmtDateTime(l.paymentDate) },
  { key: "order_date", label: "Order date", get: (_o, l) => fmtDateTime(l.orderDate) },
  { key: "tracking_code", label: "Tracking", mono: true, get: (_o, l) => l.trackingCode },
];

const HEADER_TH =
  "border-r border-b border-zinc-300 bg-zinc-100 px-2 py-2 text-left font-semibold whitespace-nowrap";
/** Header cột "report" của khối đối chiếu (nền vàng nhạt) so le với cột "tính" (nền xanh). */
const HEADER_TH_REPORT =
  "border-r border-b border-amber-300 bg-amber-100 px-2 py-2 text-left font-semibold whitespace-nowrap";
const HEADER_TH_CALC =
  "border-r border-b border-emerald-300 bg-emerald-100 px-2 py-2 text-left font-semibold whitespace-nowrap";

/** 1 thành phần cần đối chiếu: giá trị từ report (CSV) ⟷ số mình tự tính (order-level). */
interface ReconPair {
  key: string;
  label: string;
  report: (o: SaleReportOrder) => ReactNode;
  self: (r: OrderRecon | undefined) => ReactNode;
}

const RECON_PAIRS: ReconPair[] = [
  {
    key: "base",
    label: "Base",
    report: (o) => fmtNum(o.systemBaseCostTotal),
    self: (r) => fmtNum(r?.baseSelf),
  },
  {
    key: "ship",
    label: "Ship",
    report: (o) => fmtNum(o.systemShippingFeeTotal),
    self: (r) => fmtNum(r?.shipSelf),
  },
  {
    key: "tax",
    label: "Tax",
    report: (o) => fmtNum(o.systemTaxTotal),
    self: (r) => (r ? "0" : "—"), // B1: tax tự tính = 0
  },
  {
    key: "total",
    label: "Tổng",
    report: (o) => fmtNum(o.sellerPaidTotal),
    self: (r) => fmtNum(r?.selfTotal),
  },
];

/** Cột đối chiếu phẳng: mỗi pair → [report][tính] (so le), rồi Chênh lệch + trạng thái. */
interface ReconColumn {
  key: string;
  label: string;
  report: boolean;
  get: (o: SaleReportOrder, r: OrderRecon | undefined) => ReactNode;
}

const RECON_COLUMNS: ReconColumn[] = [
  ...RECON_PAIRS.flatMap((p): ReconColumn[] => [
    { key: `${p.key}_rp`, label: `${p.label} (report)`, report: true, get: (o) => p.report(o) },
    { key: `${p.key}_sf`, label: `${p.label} (tính)`, report: false, get: (_o, r) => p.self(r) },
  ]),
  { key: "recon_diff", label: "Chênh lệch", report: false, get: (_o, r) => fmtNum(r?.diff) },
  {
    key: "recon_status",
    label: "Đối soát",
    report: false,
    get: (_o, r) => (r ? <StatusBadge status={r.status} /> : "—"),
  },
];

function StatusBadge({ status }: { status: ReconStatus }) {
  const map: Record<ReconStatus, { cls: string; label: string }> = {
    MATCHED: { cls: "bg-green-100 text-green-700", label: "Khớp" },
    MISMATCH: { cls: "bg-red-100 text-red-700", label: "Lệch" },
    MISSING_PRICE: { cls: "bg-zinc-200 text-zinc-600", label: "Thiếu giá" },
  };
  const s = map[status];
  return (
    <span className={`rounded px-1.5 py-0.5 text-[11px] font-medium ${s.cls}`}>{s.label}</span>
  );
}

/**
 * Bảng phẳng giống xem DB: 1 dòng = 1 line-item. Trái: cột định danh ghim cứng. Giữa: các trường
 * KHÔNG cần đối chiếu. Phải: khối "Đối soát" — mỗi thành phần để SO LE [giá trị report] → [số mình
 * tự tính] (order-level, hiện ở dòng đầu mỗi order). Dòng cùng order tô nền xen kẽ.
 */
export function SaleReportRecordsTable({
  orders,
  reconByOrder,
}: {
  orders: readonly SaleReportOrder[];
  /** order_id → kết quả đối soát đã lưu; thiếu = chưa có snapshot (hiện "—"). */
  reconByOrder?: ReadonlyMap<string, OrderRecon>;
}) {
  const rows = orders.flatMap((order, orderIndex) =>
    order.lineItems.map((line, lineIndex) => ({ order, line, orderIndex, lineIndex })),
  );
  const showRecon = reconByOrder !== undefined;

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
              <th
                key={c.key}
                style={{ position: "sticky", top: 0, zIndex: 20 }}
                className={HEADER_TH}
              >
                {c.label}
              </th>
            ))}
            {showRecon
              ? RECON_COLUMNS.map((c) => (
                  <th
                    key={c.key}
                    style={{ position: "sticky", top: 0, zIndex: 20 }}
                    className={c.report ? HEADER_TH_REPORT : HEADER_TH_CALC}
                  >
                    {c.label}
                  </th>
                ))
              : null}
          </tr>
        </thead>
        <tbody>
          {rows.map((r) => {
            // Nền đặc xen kẽ theo order (cột ghim cần nền đặc để che nội dung cuộn dưới).
            const bg = r.orderIndex % 2 === 0 ? "bg-white" : "bg-amber-50";
            const recon = reconByOrder?.get(r.order.orderId);
            // Giá trị order-level chỉ hiện ở dòng ĐẦU của mỗi order (line 0) cho gọn.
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
                    {c.get(r.order, r.line) ?? "—"}
                  </td>
                ))}
                {SCROLL.map((c) => (
                  <td key={c.key} className={cellCls(bg, c.mono, c.wrap)}>
                    {c.get(r.order, r.line) ?? "—"}
                  </td>
                ))}
                {showRecon
                  ? RECON_COLUMNS.map((c) => (
                      <td
                        key={c.key}
                        className={
                          cellCls(bg) + (c.report ? " bg-amber-50/50" : " bg-emerald-50/50")
                        }
                      >
                        {firstLine ? c.get(r.order, recon) : ""}
                      </td>
                    ))
                  : null}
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
  return s
    .replace("T", " ")
    .replace(/\.\d+$/, "")
    .slice(0, 19);
}

function fmtNum(n: number | null | undefined): string {
  return n == null ? "—" : String(n);
}
