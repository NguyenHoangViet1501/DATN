"use client";

import { useMemo, useState } from "react";
import type { CheckDetailRow } from "@/features/revenue/schemas/reconciliation-schema";

type ColKind = "text" | "money" | "date" | "blank";

interface Col {
  label: string;
  kind: ColKind;
  header: "yellow" | "red";
  body?: "green";
  get?: (r: CheckDetailRow) => string | number | null;
}

/** Cấu trúc cột đúng layout file kế toán (2 cột phí + Seller Profit để trống; cột đỏ = Buyer Paid tự tính). */
const COLUMNS: Col[] = [
  { label: "Order ID", kind: "text", header: "yellow", get: (r) => r.orderId },
  { label: "Seller ID", kind: "text", header: "yellow", get: (r) => r.sellerId },
  { label: "Buyer Paid tự tính", kind: "money", header: "yellow", get: (r) => r.buyerPaidSelf },
  { label: "Buyer Paid thực tế", kind: "money", header: "red", get: (r) => r.buyerPaidActual },
  { label: "CL (chỉ ps các đơn plf V3)", kind: "money", header: "yellow", get: (r) => r.cl },
  { label: "Phí cổng thanh toán", kind: "blank", header: "yellow" },
  {
    label: "Trasaction fee (trả sau với seller tt qua cổng seller)",
    kind: "blank",
    header: "yellow",
  },
  {
    label: "Tổng paid tự tính đã bao gồm fee",
    kind: "money",
    header: "yellow",
    body: "green",
    get: (r) => r.totalSelfWithFee,
  },
  { label: "Buyer Paid CMS", kind: "money", header: "red", get: (r) => r.buyerPaidCms },
  {
    label: "Chênh lệch buyer paid tự tính - buyer paid cms",
    kind: "money",
    header: "yellow",
    get: (r) => r.diffSelfCms,
  },
  { label: "Note", kind: "text", header: "yellow", get: (r) => r.note },
  { label: "Seller Profit tự tính", kind: "blank", header: "yellow", body: "green" },
  { label: "Payment Date", kind: "date", header: "yellow", get: (r) => r.paymentDate },
  { label: "sup", kind: "text", header: "yellow", get: (r) => r.sup },
  { label: "", kind: "money", header: "red", get: (r) => r.buyerPaidSelf },
  { label: "scanlabel", kind: "money", header: "yellow", get: (r) => r.scanlabel },
];

/** Tiền: 2 chữ số thập phân, số âm hiển thị trong ngoặc (như Excel kế toán). null → "-". */
function fmtMoney(v: number | null | undefined): string {
  if (v === null || v === undefined) {
    return "-";
  }
  const abs = Math.abs(v).toLocaleString("en-US", {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  });
  return v < 0 ? `(${abs})` : abs;
}

/** Payment date là LocalDateTime không kèm timezone → hiển thị theo giờ đã lưu, dạng dd/MM/yyyy. */
function fmtDate(iso: string | null | undefined): string {
  if (!iso) {
    return "-";
  }
  const datePart = iso.split("T")[0];
  if (!datePart) {
    return "-";
  }
  const [y, m, d] = datePart.split("-");
  return y && m && d ? `${d}/${m}/${y}` : "-";
}

function headerCls(col: Col): string {
  const base = "border-r border-b border-zinc-400 px-2 py-2 text-center font-semibold align-bottom";
  return col.header === "red"
    ? `${base} bg-red-500 text-white`
    : `${base} bg-yellow-300 text-zinc-900`;
}

function bodyCls(col: Col): string {
  const align =
    col.kind === "money" ? "text-right" : col.kind === "text" ? "text-left" : "text-center";
  const tint = col.body === "green" ? "bg-emerald-50" : "";
  const mono = col.kind === "text" ? "font-mono" : "";
  return `border-r border-b border-zinc-200 px-2 py-1 whitespace-nowrap ${align} ${tint} ${mono}`.trim();
}

function renderCell(col: Col, r: CheckDetailRow): string {
  if (col.kind === "blank") {
    return "";
  }
  const v = col.get?.(r);
  if (col.kind === "money") {
    return fmtMoney(v as number | null);
  }
  if (col.kind === "date") {
    return fmtDate(v as string | null);
  }
  return v == null || v === "" ? "-" : String(v);
}

export function CheckDetailTable({
  items,
  loading,
  error,
  from,
  to,
  onFromChange,
  onToChange,
  onExport,
  exporting,
}: {
  items: CheckDetailRow[];
  loading: boolean;
  error: boolean;
  from: string;
  to: string;
  onFromChange: (v: string) => void;
  onToChange: (v: string) => void;
  onExport: () => void;
  exporting: boolean;
}) {
  // Tìm theo Order ID (chứa, không phân biệt hoa thường) — lọc client-side trên danh sách đã tải.
  const [search, setSearch] = useState("");
  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return q ? items.filter((r) => (r.orderId ?? "").toLowerCase().includes(q)) : items;
  }, [items, search]);

  // Tổng các cột tiền (theo danh sách đang hiển thị) cho hàng TỔNG vàng trên đầu, giống file Excel.
  const totals = useMemo(
    () =>
      COLUMNS.map((c) =>
        c.kind === "money" ? filtered.reduce((s, r) => s + (Number(c.get?.(r)) || 0), 0) : null,
      ),
    [filtered],
  );

  const stickyHeadStyle = { position: "sticky", top: 0, zIndex: 30 } as const;
  const stickyTotalStyle = { position: "sticky", top: 36, zIndex: 20 } as const;

  return (
    <div className="flex flex-col gap-3">
      <div className="flex flex-wrap items-end gap-3">
        <label className="flex flex-col gap-1 text-xs font-medium text-zinc-600">
          Từ ngày (Payment date)
          <input
            type="date"
            value={from}
            max={to || undefined}
            onChange={(e) => onFromChange(e.target.value)}
            className="rounded-md border border-zinc-300 px-2.5 py-1.5 text-sm text-zinc-800"
          />
        </label>
        <label className="flex flex-col gap-1 text-xs font-medium text-zinc-600">
          Đến ngày (Payment date)
          <input
            type="date"
            value={to}
            min={from || undefined}
            onChange={(e) => onToChange(e.target.value)}
            className="rounded-md border border-zinc-300 px-2.5 py-1.5 text-sm text-zinc-800"
          />
        </label>
        {from || to ? (
          <button
            type="button"
            onClick={() => {
              onFromChange("");
              onToChange("");
            }}
            className="rounded-md border border-zinc-300 px-3 py-1.5 text-sm font-medium text-zinc-600 hover:bg-zinc-100"
          >
            Xoá lọc ngày
          </button>
        ) : null}
        <label className="flex flex-col gap-1 text-xs font-medium text-zinc-600">
          Tìm Order ID
          <input
            type="search"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Nhập Order ID..."
            className="rounded-md border border-zinc-300 px-2.5 py-1.5 text-sm text-zinc-800"
          />
        </label>
        <button
          type="button"
          onClick={onExport}
          disabled={exporting || items.length === 0}
          className="ml-auto rounded-md border border-emerald-300 bg-emerald-50 px-3.5 py-2 text-sm font-medium text-emerald-800 transition-colors hover:bg-emerald-100 disabled:cursor-not-allowed disabled:opacity-50"
        >
          {exporting ? "Đang xuất Excel..." : "Xuất Excel (.xlsx)"}
        </button>
      </div>

      {loading ? (
        <p className="text-sm text-zinc-500">Đang tải Check detail...</p>
      ) : error ? (
        <p className="text-sm text-red-600">Không tải được Check detail. Vui lòng thử lại.</p>
      ) : items.length === 0 ? (
        <p className="text-sm text-zinc-500">Không có dữ liệu cho khoảng đã chọn.</p>
      ) : (
        <div className="max-h-[70vh] overflow-auto rounded-md border border-zinc-300">
          {filtered.length === 0 ? (
            <p className="px-3 py-2 text-sm text-zinc-500">
              Không có order khớp &ldquo;{search}&rdquo;.
            </p>
          ) : null}
          <table className="w-max border-separate border-spacing-0 text-xs">
            <thead>
              <tr style={{ height: 36 }}>
                {COLUMNS.map((c, i) => (
                  <th key={i} className={headerCls(c)} style={{ ...stickyHeadStyle, minWidth: 90 }}>
                    {c.label}
                  </th>
                ))}
              </tr>
              <tr>
                {COLUMNS.map((c, i) => (
                  <td
                    key={i}
                    className={`border-r border-b border-zinc-400 bg-yellow-100 px-2 py-1.5 font-bold ${
                      c.kind === "money" ? "text-right" : "text-center"
                    }`}
                    style={stickyTotalStyle}
                  >
                    {c.kind === "money" ? fmtMoney(totals[i]) : i === 0 ? "TỔNG" : ""}
                  </td>
                ))}
              </tr>
            </thead>
            <tbody>
              {filtered.map((r, ri) => (
                <tr key={`${r.orderId}-${ri}`} className="hover:bg-zinc-50">
                  {COLUMNS.map((c, ci) => (
                    <td key={ci} className={bodyCls(c)}>
                      {renderCell(c, r)}
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
