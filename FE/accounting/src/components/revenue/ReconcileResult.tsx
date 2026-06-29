"use client";

import { useState } from "react";
import type {
  ImportReconcile,
  OrderRecon,
  ReconStatus,
} from "@/features/revenue/schemas/reconciliation-schema";

const STATUS: Record<ReconStatus, { label: string; cls: string }> = {
  MATCHED: { label: "Khớp", cls: "bg-green-50 text-green-700" },
  MISMATCH: { label: "Lệch", cls: "bg-red-50 text-red-700" },
  MISSING_PRICE: { label: "Thiếu giá", cls: "bg-zinc-100 text-zinc-600" },
  NO_PAYMENT: { label: "Chưa TT", cls: "bg-zinc-100 text-zinc-600" },
};

export function ReconcileResult({ data }: { data: ImportReconcile }) {
  const orders = data.reconciliation.orders.items;
  const matched = orders.filter((o) => o.status === "MATCHED").length;
  const mismatch = orders.filter((o) => o.status === "MISMATCH").length;
  const missing = orders.filter((o) => o.status === "MISSING_PRICE").length;
  const noPayment = orders.filter((o) => o.status === "NO_PAYMENT").length;

  return (
    <div className="flex flex-col gap-4">
      {/* Doanh thu */}
      <div className="rounded-md border border-zinc-200 bg-white p-4">
        <h3 className="mb-2 font-semibold text-brand-navy">Doanh thu (theo ngày pay)</h3>
        <table className="text-sm">
          <tbody>
            {data.reconciliation.revenue.byDay.map((b) => (
              <tr key={b.paymentDay}>
                <td className="py-0.5 pr-6 text-zinc-500">{b.paymentDay}</td>
                <td className="py-0.5 pr-6 text-zinc-500">{b.orderCount} order</td>
                <td className="py-0.5 text-right font-medium text-brand-navy">
                  {fmt(b.sellerPaidTotal)}
                </td>
              </tr>
            ))}
            <tr className="border-t border-zinc-200">
              <td className="py-1 pr-6 font-semibold">Tổng</td>
              <td />
              <td className="py-1 text-right font-bold text-brand-navy">
                {fmt(data.reconciliation.revenue.grandTotal)}
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      {/* Tóm tắt đối soát */}
      <div className="flex flex-wrap gap-2 text-sm">
        <Badge cls="bg-zinc-100 text-zinc-700">{orders.length} order</Badge>
        <Badge cls="bg-green-50 text-green-700">{matched} khớp</Badge>
        <Badge cls="bg-red-50 text-red-700">{mismatch} lệch</Badge>
        {missing > 0 ? <Badge cls="bg-zinc-100 text-zinc-600">{missing} thiếu giá</Badge> : null}
        {noPayment > 0 ? <Badge cls="bg-zinc-100 text-zinc-600">{noPayment} chưa TT</Badge> : null}
        <span className="self-center text-xs text-zinc-500">
          (file <b>{data.sourceFile}</b> · {data.rowsImported} dòng đã lưu)
        </span>
      </div>

      {/* Bảng đối soát: seller_paid (report) vs self_total (mình tính) */}
      <div className="overflow-x-auto rounded-md border border-zinc-200">
        <table className="w-full min-w-[820px] text-xs">
          <thead>
            <tr className="bg-zinc-100 text-left text-zinc-600">
              <Th>Order</Th>
              <Th>Seller</Th>
              <Th>Tier</Th>
              <Th className="text-right">Seller paid (report)</Th>
              <Th className="text-right">Self total (mình tính)</Th>
              <Th className="text-right">Chênh lệch</Th>
              <Th>Trạng thái</Th>
            </tr>
          </thead>
          <tbody>
            {orders.map((o) => (
              <OrderRow key={o.orderId} order={o} />
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}

function OrderRow({ order: o }: { order: OrderRecon }) {
  const [open, setOpen] = useState(false);
  const badge = STATUS[o.status];
  const diffCls =
    o.diff == null ? "text-zinc-400" : o.diff === 0 ? "text-green-700" : "text-red-600 font-semibold";
  return (
    <>
      <tr
        onClick={() => setOpen((v) => !v)}
        className={
          "cursor-pointer border-b border-zinc-100 hover:bg-zinc-50 " +
          (o.status === "MISMATCH" ? "bg-red-50/30" : "")
        }
      >
        <Td>
          <span className="mr-1 text-zinc-400">{open ? "▾" : "▸"}</span>
          <span className="font-mono">{o.orderId}</span>
        </Td>
        <Td>{o.sellerId ?? "—"}</Td>
        <Td>{o.sellerTier ?? "—"}</Td>
        <Td className="text-right">{fmt(o.sellerPaidSystem)}</Td>
        <Td className="text-right">{fmt(o.selfTotal)}</Td>
        <Td className={"text-right " + diffCls}>{o.diff == null ? "—" : signed(o.diff)}</Td>
        <Td>
          <span className={`rounded px-2 py-0.5 ${badge.cls}`}>{badge.label}</span>
        </Td>
      </tr>
      {open ? (
        <tr>
          <td colSpan={7} className="bg-amber-50/30 px-4 py-3">
            <div className="mb-2 text-xs text-zinc-600">
              Self total = base {fmt(o.baseSelf)} + ship {fmt(o.shipSelf)} + scan {fmt(o.scanSelf)} ·
              partner {o.partnerName ?? "—"} · pay {fmtDate(o.paymentDate)}
            </div>
            <table className="w-full text-[11px]">
              <thead>
                <tr className="text-left text-zinc-500">
                  <Th>SKU</Th>
                  <Th className="text-right">Qty</Th>
                  <Th className="text-right">Giá tier</Th>
                  <Th className="text-right">Print</Th>
                  <Th className="text-right">Priority</Th>
                  <Th className="text-right">Scan</Th>
                  <Th className="text-right">Base line</Th>
                  <Th>Ghi chú</Th>
                </tr>
              </thead>
              <tbody>
                {o.lines.map((l, i) => (
                  <tr key={`${l.sku}-${i}`} className={l.priced ? "" : "text-zinc-400"}>
                    <Td className="font-mono">{l.sku ?? "—"}</Td>
                    <Td className="text-right">{l.qty ?? "—"}</Td>
                    <Td className="text-right">{fmt(l.tierPrice)}</Td>
                    <Td className="text-right">{fmt(l.printFee)}</Td>
                    <Td className="text-right">{fmt(l.priorityFee)}</Td>
                    <Td className="text-right">{fmt(l.scanFee)}</Td>
                    <Td className="text-right">{fmt(l.baseLine)}</Td>
                    <Td>{l.note ?? (l.priced ? "" : "thiếu giá")}</Td>
                  </tr>
                ))}
              </tbody>
            </table>
          </td>
        </tr>
      ) : null}
    </>
  );
}

function Th({ children, className = "" }: { children?: React.ReactNode; className?: string }) {
  return <th className={"whitespace-nowrap px-3 py-2 font-medium " + className}>{children}</th>;
}
function Td({ children, className = "" }: { children?: React.ReactNode; className?: string }) {
  return <td className={"whitespace-nowrap px-3 py-1.5 align-top text-zinc-700 " + className}>{children}</td>;
}
function Badge({ children, cls }: { children: React.ReactNode; cls: string }) {
  return <span className={`rounded px-2 py-1 font-medium ${cls}`}>{children}</span>;
}

function fmt(n: number | null | undefined): string {
  return n == null ? "—" : n.toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}
function signed(n: number): string {
  const s = n.toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  return n > 0 ? "+" + s : s;
}
function fmtDate(s: string | null): string {
  return s ? s.replace("T", " ").slice(0, 19) : "—";
}
