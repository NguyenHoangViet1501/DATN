"use client";

import { useEffect, useMemo, useRef, useState } from "react";
import type { CSSProperties } from "react";
import { createPortal } from "react-dom";
import { ChevronLeft, ChevronRight, Download, Filter, X } from "lucide-react";
import { Button } from "@/components/ui/Button";
import type {
  CheckDetailRow,
  CheckDetailGrandTotals,
} from "@/features/revenue/schemas/reconciliation-schema";

type ColKind = "text" | "money" | "date" | "blank" | "note";

interface Col {
  label: string;
  kind: ColKind;
  header: "yellow" | "red";
  body?: "green";
  width: number;
  get?: (r: CheckDetailRow) => string | number | null;
  filterable?: boolean;
  totalKey?: keyof CheckDetailGrandTotals;
  filterKey?: string;
}

const COLUMNS: Col[] = [
  { label: "Order ID", kind: "text", header: "yellow", width: 165, get: (r) => r.orderId },
  { label: "Seller ID", kind: "text", header: "yellow", width: 105, get: (r) => r.sellerId, filterable: true, filterKey: "sellerId" },
  { label: "Buyer Paid tự tính", kind: "money", header: "yellow", width: 130, get: (r) => r.buyerPaidSelf, filterable: true, totalKey: "buyerPaidSelf", filterKey: "buyerPaidSelf" },
  { label: "Buyer Paid thực tế", kind: "money", header: "red", width: 130, get: (r) => r.buyerPaidActual, filterable: true, totalKey: "buyerPaidActual", filterKey: "buyerPaidActual" },
  {
    label: "CL (chỉ ps các đơn plf V3)",
    kind: "money",
    header: "yellow",
    width: 140,
    get: (r) => r.cl,
    filterable: true,
    totalKey: "cl",
    filterKey: "cl",
  },
  { label: "Phí cổng thanh toán", kind: "blank", header: "yellow", width: 120 },
  {
    label: "Trasaction fee (trả sau với seller tt qua cổng seller)",
    kind: "blank",
    header: "yellow",
    width: 150,
  },
  {
    label: "Tổng paid tự tính đã bao gồm fee",
    kind: "money",
    header: "yellow",
    body: "green",
    width: 150,
    get: (r) => r.totalSelfWithFee,
    filterable: true,
    totalKey: "totalSelfWithFee",
    filterKey: "totalSelfWithFee",
  },
  { label: "Buyer Paid CMS", kind: "money", header: "red", width: 130, get: (r) => r.buyerPaidCms, filterable: true, totalKey: "buyerPaidCms", filterKey: "buyerPaidCms" },
  {
    label: "Chênh lệch buyer paid tự tính - buyer paid cms",
    kind: "money",
    header: "yellow",
    width: 160,
    get: (r) => r.diffSelfCms,
    filterable: true,
    totalKey: "diffSelfCms",
    filterKey: "diffSelfCms",
  },
  { label: "Note", kind: "note", header: "yellow", width: 220, get: (r) => r.note, filterable: true, filterKey: "note" },
  { label: "Seller Profit tự tính", kind: "blank", header: "yellow", body: "green", width: 130 },
  { label: "Payment Date", kind: "date", header: "yellow", width: 110, get: (r) => r.paymentDate, filterable: true, filterKey: "paymentDate" },
  { label: "sup", kind: "text", header: "yellow", width: 100, get: (r) => r.sup, filterable: true, filterKey: "sup" },
  { label: "", kind: "money", header: "red", width: 130, get: (r) => r.buyerPaidCms, filterable: true, totalKey: "buyerPaidCms", filterKey: "buyerPaidCms" },
  { label: "scanlabel", kind: "money", header: "yellow", width: 110, get: (r) => r.scanlabel, filterable: true, totalKey: "scanlabel", filterKey: "scanlabel" },
  { label: "Discount", kind: "money", header: "yellow", width: 110, get: (r) => r.discount, filterable: true, totalKey: "discount", filterKey: "discount" },
  {
    label: "Tổng Buyer Paid (report)",
    kind: "money",
    header: "yellow",
    width: 140,
    get: (r) => r.sellerPaidReport,
    filterable: true,
    totalKey: "sellerPaidReport",
    filterKey: "sellerPaidReport",
  },
];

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

/**
 * Parse 1 giá trị tiền về số. Giá trị truyền vào dropdown lọc có thể là số thô ("1234.56") HOẶC đã
 * format sẵn có dấu phẩy ngăn nghìn ("1,234.56") / dấu ngoặc âm ("(1,234.56)"). Trước đây dùng thẳng
 * Number() → chuỗi có dấu phẩy (≥1000) ra NaN. Ở đây bỏ phẩy/khoảng trắng, hiểu ngoặc = âm.
 */
function parseMoney(v: string): number {
  const s = String(v).trim();
  const negative = s.startsWith("(") && s.endsWith(")");
  const cleaned = s.replace(/[(),\s]/g, "");
  const n = Number(cleaned);
  if (Number.isNaN(n)) {
    return NaN;
  }
  return negative ? -n : n;
}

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
  const base = "border-r border-b border-zinc-400 px-2 py-2 text-center font-bold align-bottom whitespace-nowrap";
  return col.header === "red"
    ? `${base} bg-red-500 text-white`
    : `${base} bg-yellow-300 text-zinc-900`;
}

function bodyCls(col: Col): string {
  const align =
    col.kind === "money" ? "text-right" : col.kind === "text" ? "text-left" : "text-center";
  const tint = col.body === "green" ? "bg-emerald-50" : "bg-white";
  const mono = col.kind === "text" || col.kind === "money" ? "font-mono" : "";
  return `border-r border-b border-zinc-200 px-2.5 py-1.5 whitespace-nowrap text-xs text-zinc-800 ${align} ${tint} ${mono}`.trim();
}

const PINNED_WIDTHS = [165, 105] as const;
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
    zIndex: 20,
    minWidth: COLUMNS[i]?.width ?? 100,
    width: COLUMNS[i]?.width ?? 100,
  };
}

function getTotalStyle(i: number): CSSProperties {
  if (i < 2) {
    return {
      position: "sticky",
      top: 42,
      left: PINNED_LEFTS[i],
      zIndex: 35,
      minWidth: PINNED_WIDTHS[i],
      width: PINNED_WIDTHS[i],
    };
  }
  return {
    position: "sticky",
    top: 42,
    zIndex: 20,
    minWidth: COLUMNS[i]?.width ?? 100,
    width: COLUMNS[i]?.width ?? 100,
  };
}

function getBodyStyle(i: number): CSSProperties {
  if (i < 2) {
    return {
      position: "sticky",
      left: PINNED_LEFTS[i],
      zIndex: 20,
      minWidth: PINNED_WIDTHS[i],
      width: PINNED_WIDTHS[i],
    };
  }
  return {
    minWidth: COLUMNS[i]?.width ?? 100,
    width: COLUMNS[i]?.width ?? 100,
  };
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
  page,
  totalPages,
  totalElements,
  grandTotals,
  search,
  onSearchChange,
  selectedFilters,
  onFilterChange,
  uniqueValues,
  onClearAllFilters,
  onPageChange,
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
  page: number;
  totalPages: number;
  totalElements: number;
  grandTotals?: CheckDetailGrandTotals | undefined;
  search: string;
  onSearchChange: (v: string) => void;
  selectedFilters: Record<string, Set<string> | null>;
  onFilterChange: (key: string, vals: Set<string> | null) => void;
  uniqueValues: Record<string, (string | number)[]>;
  onClearAllFilters: () => void;
  onPageChange: (page: number) => void;
}) {
  const getColValues = (filterKey?: string) => {
    if (!filterKey) return [];
    const vals = uniqueValues[filterKey] ?? [];
    return vals.map((val) => {
      if (typeof val === "number") {
        return val.toFixed(2);
      }
      return String(val);
    });
  };

  const filtered = items;

  const totals = useMemo(
    () =>
      COLUMNS.map((c) => {
        if (c.kind !== "money") return null;
        if (grandTotals && c.totalKey) return grandTotals[c.totalKey];
        return filtered.reduce((s, r) => s + (Number(c.get?.(r)) || 0), 0);
      }),
    [filtered, grandTotals],
  );

  const filterCount = Object.values(selectedFilters)
    .filter((s) => s !== null)
    .reduce((acc, s) => acc + (s?.size ?? 0), 0);

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-zinc-200/80 bg-white p-4 shadow-2xs">
        <div className="flex flex-wrap items-center gap-3">
          <div className="flex items-center gap-2 text-xs font-medium text-zinc-600">
            <span>Order ID:</span>
            <input
              type="search"
              value={search}
              onChange={(e) => onSearchChange(e.target.value)}
              placeholder="Tìm Order ID..."
              className="w-36 rounded-lg border border-zinc-200 bg-white px-3 py-1 text-xs text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none"
            />
          </div>

          <div className="flex items-center gap-2 text-xs font-medium text-zinc-600">
            <span>Payment date:</span>
            <input
              type="date"
              aria-label="Từ ngày payment"
              value={from}
              max={to || undefined}
              onChange={(e) => onFromChange(e.target.value)}
              className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-xs text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none"
            />
            <span>→</span>
            <input
              type="date"
              aria-label="Đến ngày payment"
              value={to}
              min={from || undefined}
              onChange={(e) => onToChange(e.target.value)}
              className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-xs text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none"
            />
          </div>

          {from || to ? (
            <Button
              variant="ghost"
              size="sm"
              leftIcon={<X className="h-3.5 w-3.5" />}
              onClick={() => {
                onFromChange("");
                onToChange("");
              }}
            >
              Xóa lọc ngày
            </Button>
          ) : null}

          {filterCount > 0 ? (
            <Button
              variant="outline"
              size="sm"
              leftIcon={<Filter className="h-3.5 w-3.5 text-amber-600" />}
              onClick={onClearAllFilters}
            >
              Xóa lọc ({filterCount} giá trị)
            </Button>
          ) : null}
        </div>

        <Button
          variant="outline"
          size="sm"
          leftIcon={<Download className="h-3.5 w-3.5 text-red-600" />}
          onClick={onExport}
          disabled={exporting || items.length === 0}
          loading={exporting}
        >
          Xuất Excel (.xlsx)
        </Button>
      </div>

      {loading ? (
        <div className="flex h-32 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
          Đang tải Check detail...
        </div>
      ) : error ? (
        <div className="flex flex-col items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được Check detail. Vui lòng thử lại.</span>
        </div>
      ) : items.length === 0 ? (
        <div className="flex h-32 flex-col items-center justify-center gap-2 rounded-xl border border-dashed border-zinc-200 p-6 text-center text-sm text-zinc-500">
          <p>Không có dữ liệu cho khoảng ngày hoặc bộ lọc đã chọn.</p>
        </div>
      ) : (
        <div className="flex flex-col gap-4">
          <div className="max-h-[72vh] overflow-auto rounded-xl border border-zinc-200/80 bg-white shadow-xs">
            {filtered.length === 0 ? (
              <p className="px-3 py-2 text-sm text-zinc-500">
                Không có order khớp &ldquo;{search}&rdquo;.
              </p>
            ) : null}
            <table className="w-max border-separate border-spacing-0 text-xs">
              <colgroup>
                {COLUMNS.map((c, i) => (
                  <col key={i} style={{ width: c.width, minWidth: c.width }} />
                ))}
              </colgroup>
              <thead>
                <tr style={{ height: 42 }}>
                  {COLUMNS.map((c, i) => {
                    const isLastPinned = i === 1;
                    return (
                      <th
                        key={i}
                        className={`${headerCls(c)} relative ${isLastPinned ? "border-r-2 border-r-slate-300" : ""}`}
                        style={getHeadStyle(i)}
                      >
                        <div className="flex items-center justify-center gap-1.5">
                          <span>{c.label}</span>
                          {c.filterable && c.filterKey && (
                            <ClFilterDropdown
                              allValues={getColValues(c.filterKey)}
                              selectedValues={selectedFilters[c.filterKey] ?? null}
                              onApplyFilter={(vals) => onFilterChange(c.filterKey!, vals)}
                              isMoney={c.kind === "money"}
                            />
                          )}
                        </div>
                      </th>
                    );
                  })}
                </tr>

                {/* Hàng TỔNG đặt ngay dưới Header (Top Sticky Row 2) */}
                <tr className="bg-amber-100 font-bold border-b border-zinc-300 text-slate-900">
                  {COLUMNS.map((c, i) => {
                    const isLastPinned = i === 1;
                    return (
                      <td
                        key={i}
                        className={`border-r border-b border-zinc-300 bg-amber-100 px-2.5 py-2 font-bold ${
                          c.kind === "money" ? "text-right font-mono" : "text-center font-bold"
                        } ${isLastPinned ? "border-r-2 border-r-slate-300" : ""}`}
                        style={getTotalStyle(i)}
                      >
                        {c.kind === "money" ? fmtMoney(totals[i]) : i === 0 ? "TỔNG" : ""}
                      </td>
                    );
                  })}
                </tr>
              </thead>
              <tbody className="divide-y divide-zinc-100">
                {filtered.map((r, ri) => {
                  const isEven = ri % 2 === 0;
                  const pinnedBg = isEven ? "bg-white" : "bg-orange-50";
                  return (
                    <tr key={`${r.orderId}-${ri}`} className="hover:bg-orange-50/60 transition-colors">
                      {COLUMNS.map((c, ci) => {
                        const isLastPinned = ci === 1;
                        return c.kind === "note" ? (
                          <td
                            key={ci}
                            className="w-[220px] whitespace-normal border-r border-b border-zinc-200 px-2 py-1 align-top bg-white"
                          >
                            <NoteCell orderId={r.orderId} note={r.note ?? ""} onSave={onSaveNote} />
                          </td>
                        ) : (
                          <td
                            key={ci}
                            className={`${bodyCls(c)} ${ci < 2 ? pinnedBg : ""} ${
                              isLastPinned ? "border-r-2 border-r-slate-300" : ""
                            }`}
                            style={getBodyStyle(ci)}
                          >
                            {renderCell(c, r)}
                          </td>
                        );
                      })}
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>

          <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between text-xs text-zinc-500">
            <span>
              Hiển thị trang <strong className="font-semibold text-zinc-800">{page + 1}</strong> /{" "}
              <strong className="font-semibold text-zinc-800">{Math.max(totalPages, 1)}</strong> · Tổng số{" "}
              <strong className="font-semibold text-zinc-800">{totalElements}</strong> order
            </span>
            <div className="flex items-center gap-2">
              <Button
                variant="outline"
                size="sm"
                leftIcon={<ChevronLeft className="h-4 w-4" />}
                onClick={() => onPageChange(page - 1)}
                disabled={page <= 0}
              >
                Trang trước
              </Button>
              <Button
                variant="outline"
                size="sm"
                rightIcon={<ChevronRight className="h-4 w-4" />}
                onClick={() => onPageChange(page + 1)}
                disabled={page + 1 >= totalPages}
              >
                Trang sau
              </Button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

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
          className="min-h-[2rem] min-w-0 flex-1 resize-none overflow-hidden break-words rounded-lg border border-brand bg-white px-2 py-1 text-xs text-zinc-800 focus:outline-none focus:ring-2 focus:ring-brand/20"
        />
        <button
          type="button"
          onClick={save}
          title="Lưu (Ctrl+Enter)"
          aria-label="Lưu ghi chú"
          className="shrink-0 rounded-lg p-1 text-emerald-600 hover:bg-emerald-50 transition-colors"
        >
          ✓
        </button>
        <button
          type="button"
          onClick={cancel}
          title="Huỷ (Esc)"
          aria-label="Huỷ sửa ghi chú"
          className="shrink-0 rounded-lg p-1 text-red-500 hover:bg-red-50 transition-colors"
        >
          ✕
        </button>
      </div>
    );
  }

  return (
    <div className="group flex w-full items-start gap-1">
      <span className="min-w-0 flex-1 whitespace-pre-wrap [overflow-wrap:anywhere] leading-snug">
        {note ? note : <span className="text-zinc-400 italic">Thêm ghi chú…</span>}
      </span>
      <button
        type="button"
        onClick={() => {
          setDraft(note);
          setEditing(true);
        }}
        title="Sửa ghi chú"
        aria-label={`Sửa ghi chú cho order ${orderId}`}
        className="shrink-0 rounded-lg p-1 text-zinc-400 opacity-0 transition-all hover:bg-zinc-100 hover:text-zinc-700 focus:opacity-100 group-hover:opacity-100"
      >
        ✎
      </button>
    </div>
  );
}

function FunnelIcon({ className, isFiltered }: { className?: string; isFiltered: boolean }) {
  return (
    <svg
      xmlns="http://www.w3.org/2000/svg"
      fill={isFiltered ? "currentColor" : "none"}
      viewBox="0 0 24 24"
      strokeWidth={2.5}
      stroke="currentColor"
      className={className}
    >
      <path
        strokeLinecap="round"
        strokeLinejoin="round"
        d="M12 3c2.755 0 5.455.232 8.083.678.533.09.917.556.917 1.096v1.044a2.25 2.25 0 0 1-.659 1.591l-5.432 5.432a2.25 2.25 0 0 0-.659 1.591v2.927a2.25 2.25 0 0 1-1.244 2.013L9.75 21v-6.568a2.25 2.25 0 0 0-.659-1.591L3.659 7.409A2.25 2.25 0 0 1 3 5.818V4.774c0-.54.384-1.006.917-1.096A48.32 48.32 0 0 1 12 3Z"
      />
    </svg>
  );
}

export function ClFilterDropdown({
  allValues,
  selectedValues,
  onApplyFilter,
  isMoney = false,
}: {
  allValues: string[];
  selectedValues: Set<string> | null;
  onApplyFilter: (vals: Set<string> | null) => void;
  isMoney?: boolean;
}) {
  const [open, setOpen] = useState(false);
  const [search, setSearch] = useState("");
  const [tempSelected, setTempSelected] = useState<Set<string>>(new Set());
  const [coords, setCoords] = useState<{ top: number; left: number } | null>(null);
  const containerRef = useRef<HTMLDivElement>(null);
  const buttonRef = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    if (open) {
      if (selectedValues === null) {
        setTempSelected(new Set(allValues));
      } else {
        setTempSelected(new Set(selectedValues));
      }
      setSearch("");
    }
  }, [open, selectedValues, allValues]);

  useEffect(() => {
    const handleOutsideClick = (e: MouseEvent) => {
      if (buttonRef.current && buttonRef.current.contains(e.target as Node)) {
        return;
      }
      if (containerRef.current && !containerRef.current.contains(e.target as Node)) {
        setOpen(false);
      }
    };
    const handleScrollOrResize = (e: Event) => {
      if (
        e.type === "scroll" &&
        containerRef.current &&
        containerRef.current.contains(e.target as Node)
      ) {
        return;
      }
      setOpen(false);
    };

    if (open) {
      document.addEventListener("mousedown", handleOutsideClick);
      window.addEventListener("scroll", handleScrollOrResize, true);
      window.addEventListener("resize", handleScrollOrResize);
    }
    return () => {
      document.removeEventListener("mousedown", handleOutsideClick);
      window.removeEventListener("scroll", handleScrollOrResize, true);
      window.removeEventListener("resize", handleScrollOrResize);
    };
  }, [open]);

  const filteredOptions = useMemo(() => {
    const q = search.trim().toLowerCase();
    if (!q) return allValues;
    return allValues.filter((v) => {
      const displayVal = isMoney ? fmtMoney(parseMoney(v)) : (v === "" ? "(Rỗng)" : v);
      return displayVal.toLowerCase().includes(q);
    });
  }, [allValues, search, isMoney]);

  const handleToggleValue = (val: string) => {
    const next = new Set(tempSelected);
    if (next.has(val)) {
      next.delete(val);
    } else {
      next.add(val);
    }
    setTempSelected(next);
  };

  const handleSelectAll = () => {
    setTempSelected(new Set(allValues));
  };

  const handleClearAll = () => {
    setTempSelected(new Set());
  };

  const handleSelectOnlyDiff = () => {
    const diffs = allValues.filter((v) => {
      if (v.trim() === "") {
        return false;
      }
      const n = parseMoney(v);
      return !Number.isNaN(n) && n !== 0;
    });
    setTempSelected(new Set(diffs));
  };

  const handleApply = () => {
    if (tempSelected.size === allValues.length) {
      onApplyFilter(null);
    } else {
      onApplyFilter(tempSelected);
    }
    setOpen(false);
  };

  const handleCancel = () => {
    setOpen(false);
  };

  const handleToggle = () => {
    if (open) {
      setOpen(false);
    } else {
      if (buttonRef.current) {
        const rect = buttonRef.current.getBoundingClientRect();
        setCoords({
          top: rect.bottom + 6,
          left: Math.max(10, rect.right - 256),
        });
      }
      setOpen(true);
    }
  };

  const isFiltered = selectedValues !== null;

  return (
    <div className="relative inline-block text-left">
      <button
        ref={buttonRef}
        type="button"
        onClick={handleToggle}
        className={`rounded p-1 hover:bg-zinc-200/50 transition-colors flex items-center justify-center ${
          isFiltered ? "text-emerald-700 font-bold" : "text-zinc-400 hover:text-zinc-600"
        }`}
        title="Lọc chênh lệch (CL)"
      >
        <FunnelIcon className="w-3.5 h-3.5" isFiltered={isFiltered} />
      </button>

      {open &&
        coords &&
        createPortal(
          <div
            ref={containerRef}
            style={{
              position: "fixed",
              top: coords.top,
              left: coords.left,
            }}
            className="w-64 rounded-xl border border-zinc-200 bg-white p-3 shadow-xl z-[9999] text-xs text-zinc-700 font-normal animate-in fade-in duration-100"
          >
            <div className="flex flex-wrap gap-1.5 mb-2 pb-2 border-b border-zinc-100">
              <button
                type="button"
                onClick={handleSelectAll}
                className="px-2 py-0.5 rounded-md bg-zinc-100 hover:bg-zinc-200 text-[10px] font-medium transition-colors"
              >
                Tất cả
              </button>
              <button
                type="button"
                onClick={handleClearAll}
                className="px-2 py-0.5 rounded-md bg-zinc-100 hover:bg-zinc-200 text-[10px] font-medium transition-colors"
              >
                Bỏ chọn
              </button>
              <button
                type="button"
                onClick={handleSelectOnlyDiff}
                className="px-2 py-0.5 rounded-md bg-amber-50 text-amber-900 border border-amber-200 hover:bg-amber-100 text-[10px] font-semibold transition-colors"
                title="Chỉ lọc các dòng có chênh lệch khác 0"
              >
                Chỉ chọn lệch (≠ 0)
              </button>
            </div>

            <input
              type="search"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Tìm giá trị..."
              className="w-full mb-2 rounded-lg border border-zinc-200 px-2.5 py-1 text-xs focus:outline-none focus:border-brand"
            />

            <div className="max-h-40 overflow-y-auto mb-3 border border-zinc-200 rounded-lg p-1.5 bg-zinc-50 flex flex-col gap-1">
              {filteredOptions.length === 0 ? (
                <span className="text-zinc-400 p-2 text-center text-xs">Không tìm thấy giá trị</span>
              ) : (
                filteredOptions.map((val) => (
                  <label
                    key={val}
                    className="flex items-center gap-2 hover:bg-zinc-200/60 px-1.5 py-1 rounded cursor-pointer transition-colors"
                  >
                    <input
                      type="checkbox"
                      checked={tempSelected.has(val)}
                      onChange={() => handleToggleValue(val)}
                      className="rounded border-zinc-300 text-brand focus:ring-brand w-3.5 h-3.5 cursor-pointer"
                    />
                    <span className="font-mono text-zinc-800 text-[11px]">
                      {isMoney ? fmtMoney(parseMoney(val)) : (val === "" ? "(Rỗng)" : val)}
                    </span>
                  </label>
                ))
              )}
            </div>

            <div className="flex justify-end gap-2 border-t border-zinc-100 pt-2">
              <Button variant="ghost" size="sm" onClick={handleCancel}>
                Hủy
              </Button>
              <Button variant="primary" size="sm" onClick={handleApply}>
                Áp dụng
              </Button>
            </div>
          </div>,
          document.body,
        )}
    </div>
  );
}
