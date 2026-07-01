"use client";

import { useEffect, useMemo, useRef, useState } from "react";
import type { CSSProperties } from "react";
import type { CheckDetailRow } from "@/features/revenue/schemas/reconciliation-schema";

type ColKind = "text" | "money" | "date" | "blank" | "note";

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
  { label: "Note", kind: "note", header: "yellow", get: (r) => r.note },
  { label: "Seller Profit tự tính", kind: "blank", header: "yellow", body: "green" },
  { label: "Payment Date", kind: "date", header: "yellow", get: (r) => r.paymentDate },
  { label: "sup", kind: "text", header: "yellow", get: (r) => r.sup },
  { label: "", kind: "money", header: "red", get: (r) => r.buyerPaidSelf },
  { label: "scanlabel", kind: "money", header: "yellow", get: (r) => r.scanlabel },
  { label: "Discount", kind: "money", header: "yellow", get: (r) => r.discount },
  { label: "Tổng Buyer Paid (report)", kind: "money", header: "yellow", get: (r) => r.sellerPaidReport },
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

const PINNED_WIDTHS = [165, 90] as const;
const PINNED_LEFTS = [0, 165] as const;

function getHeadStyle(i: number): CSSProperties {
  if (i < 2) {
    return {
      position: "sticky",
      top: 0,
      left: PINNED_LEFTS[i],
      zIndex: 40,
      minWidth: PINNED_WIDTHS[i],
      width: PINNED_WIDTHS[i],
    };
  }
  return {
    position: "sticky",
    top: 0,
    zIndex: 30,
    minWidth: 90,
  };
}

function getTotalStyle(i: number): CSSProperties {
  if (i < 2) {
    return {
      position: "sticky",
      top: 36,
      left: PINNED_LEFTS[i],
      zIndex: 35,
      minWidth: PINNED_WIDTHS[i],
      width: PINNED_WIDTHS[i],
    };
  }
  return {
    position: "sticky",
    top: 36,
    zIndex: 20,
  };
}

function getBodyStyle(i: number): CSSProperties {
  if (i < 2) {
    return {
      position: "sticky",
      left: PINNED_LEFTS[i],
      zIndex: 10,
      minWidth: PINNED_WIDTHS[i],
      width: PINNED_WIDTHS[i],
    };
  }
  return {};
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
  onSaveNote,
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
  onSaveNote: (orderId: string, note: string) => void;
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
                  <th key={i} className={headerCls(c)} style={getHeadStyle(i)}>
                    {c.label}
                  </th>
                ))}
              </tr>
              <tr>
                {COLUMNS.map((c, i) => (
                  <td
                    key={i}
                    className={`border-r border-b border-zinc-400 bg-yellow-100 px-2 py-1.5 font-bold ${c.kind === "money" ? "text-right" : "text-center"
                      }`}
                    style={getTotalStyle(i)}
                  >
                    {c.kind === "money" ? fmtMoney(totals[i]) : i === 0 ? "TỔNG" : ""}
                  </td>
                ))}
              </tr>
            </thead>
            <tbody>
              {filtered.map((r, ri) => (
                <tr key={`${r.orderId}-${ri}`} className="group hover:bg-zinc-50">
                  {COLUMNS.map((c, ci) =>
                    c.kind === "note" ? (
                      <td
                        key={ci}
                        className="w-[220px] whitespace-normal border-r border-b border-zinc-200 px-2 py-1 align-top"
                      >
                        <NoteCell orderId={r.orderId} note={r.note ?? ""} onSave={onSaveNote} />
                      </td>
                    ) : (
                      <td
                        key={ci}
                        className={`${bodyCls(c)} ${ci < 2 ? "bg-white group-hover:bg-zinc-50" : ""
                          }`}
                        style={getBodyStyle(ci)}
                      >
                        {renderCell(c, r)}
                      </td>
                    ),
                  )}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}

/** Ô ghi chú sửa được (giống báo cáo Seller) — lưu theo orderId khi bấm ✓ hoặc Ctrl+Enter. */
function NoteCell({
  orderId,
  note,
  onSave,
}: {
  orderId: string | null;
  note: string;
  onSave: (orderId: string, note: string) => void;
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

  const cancel = () => {
    setDraft(note);
    setEditing(false);
  };
  const save = () => {
    const trimmed = draft.trim();
    if (trimmed !== note.trim()) {
      onSave(orderId, trimmed);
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
          aria-label={`Ghi chú cho order ${orderId}`}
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
          ✓
        </button>
        <button
          type="button"
          onClick={cancel}
          title="Huỷ (Esc)"
          aria-label="Huỷ sửa ghi chú"
          className="shrink-0 rounded p-1 text-red-500 hover:bg-red-50"
        >
          ✕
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
        onClick={() => {
          setDraft(note);
          setEditing(true);
        }}
        title="Sửa ghi chú"
        aria-label={`Sửa ghi chú cho order ${orderId}`}
        className="shrink-0 rounded p-1 text-zinc-400 opacity-0 transition-opacity hover:bg-zinc-100 hover:text-zinc-600 focus:opacity-100 group-hover:opacity-100"
      >
        ✎
      </button>
    </div>
  );
}
