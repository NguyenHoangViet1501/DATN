"use client";

import { useEffect, useMemo, useRef, useState } from "react";
import { Filter } from "lucide-react";
import { Button } from "@/components/ui/Button";
import type { SellerSummary } from "@/features/revenue/schemas/reconciliation-schema";
import { ClFilterDropdown } from "./CheckDetailTable";

const HEADER_TH =
  "border-r border-b border-zinc-200 bg-slate-100 px-3 py-2.5 text-left font-bold text-slate-800 shadow-2xs whitespace-nowrap";
const HEADER_TH_REPORT =
  "border-r border-b border-amber-200 bg-amber-100 px-3 py-2.5 text-left font-bold text-amber-900 shadow-2xs whitespace-nowrap";
const HEADER_TH_CALC =
  "border-r border-b border-emerald-200 bg-emerald-100 px-3 py-2.5 text-left font-bold text-emerald-900 shadow-2xs whitespace-nowrap";

const COLUMN_WIDTHS = [120, 180, 120, 120, 120, 140, 140, 120, 260] as const;

export function SellerSummaryTable({
  items,
  onSaveNote,
}: {
  items: readonly SellerSummary[];
  onSaveNote: (sellerId: string, note: string) => void;
}) {
  const [selectedFilters, setSelectedFilters] = useState<Record<string, Set<string> | null>>({});

  const predicates = useMemo(() => {
    const sellerIdSet = selectedFilters.sellerId;
    const sellerEmailSet = selectedFilters.sellerEmail;
    const selfSet = selectedFilters.buyerPaidSelf;
    const cmsSet = selectedFilters.sellerPaidSystem;
    const actualSet = selectedFilters.buyerPaidActual;
    const clActualSelfSet = selectedFilters.clActualSelf;
    const clSelfCmsSet = selectedFilters.clSelfCms;
    const tierDiffSet = selectedFilters.tierDiffT6T0;
    const noteSet = selectedFilters.note;

    return {
      sellerId: (s: SellerSummary) => !sellerIdSet || sellerIdSet.has(s.sellerId ?? ""),
      sellerEmail: (s: SellerSummary) => !sellerEmailSet || sellerEmailSet.has(s.sellerEmail ?? ""),
      buyerPaidSelf: (s: SellerSummary) => !selfSet || selfSet.has(fmtNum(s.buyerPaidSelf)),
      sellerPaidSystem: (s: SellerSummary) => !cmsSet || cmsSet.has(fmtNum(s.sellerPaidSystem)),
      buyerPaidActual: (s: SellerSummary) => !actualSet || actualSet.has(fmtNum(s.buyerPaidActual)),
      clActualSelf: (s: SellerSummary) => !clActualSelfSet || clActualSelfSet.has(fmtDiff((s.buyerPaidActual ?? 0) - (s.buyerPaidSelf ?? 0))),
      clSelfCms: (s: SellerSummary) => !clSelfCmsSet || clSelfCmsSet.has(fmtDiff((s.buyerPaidSelf ?? 0) - (s.sellerPaidSystem ?? 0))),
      tierDiffT6T0: (s: SellerSummary) => !tierDiffSet || tierDiffSet.has(fmtNum(s.tierDiffT6T0)),
      note: (s: SellerSummary) => !noteSet || noteSet.has(s.note ?? ""),
    };
  }, [selectedFilters]);

  const filteredItems = useMemo(() => {
    return items.filter((s) =>
      predicates.sellerId(s) &&
      predicates.sellerEmail(s) &&
      predicates.buyerPaidSelf(s) &&
      predicates.sellerPaidSystem(s) &&
      predicates.buyerPaidActual(s) &&
      predicates.clActualSelf(s) &&
      predicates.clSelfCms(s) &&
      predicates.tierDiffT6T0(s) &&
      predicates.note(s)
    );
  }, [items, predicates]);

  const uniqueValues = useMemo(() => {
    const filterExcept = (key: keyof typeof predicates) => {
      return items.filter((s) => {
        return (Object.keys(predicates) as Array<keyof typeof predicates>).every((k) => {
          if (k === key) return true;
          return predicates[k](s);
        });
      });
    };

    return {
      sellerId: Array.from(new Set(filterExcept("sellerId").map(s => s.sellerId ?? ""))).sort(),
      sellerEmail: Array.from(new Set(filterExcept("sellerEmail").map(s => s.sellerEmail ?? ""))).sort(),
      buyerPaidSelf: Array.from(new Set(filterExcept("buyerPaidSelf").map(s => fmtNum(s.buyerPaidSelf)))).sort(),
      sellerPaidSystem: Array.from(new Set(filterExcept("sellerPaidSystem").map(s => fmtNum(s.sellerPaidSystem)))).sort(),
      buyerPaidActual: Array.from(new Set(filterExcept("buyerPaidActual").map(s => fmtNum(s.buyerPaidActual)))).sort(),
      clActualSelf: Array.from(new Set(filterExcept("clActualSelf").map(s => fmtDiff((s.buyerPaidActual ?? 0) - (s.buyerPaidSelf ?? 0))))).sort(),
      clSelfCms: Array.from(new Set(filterExcept("clSelfCms").map(s => fmtDiff((s.buyerPaidSelf ?? 0) - (s.sellerPaidSystem ?? 0))))).sort(),
      tierDiffT6T0: Array.from(new Set(filterExcept("tierDiffT6T0").map(s => fmtNum(s.tierDiffT6T0)))).sort(),
      note: Array.from(new Set(filterExcept("note").map(s => s.note ?? ""))).sort(),
    };
  }, [items, predicates]);

  const activeFiltersCount = useMemo(() => {
    return Object.values(selectedFilters).reduce((acc, set) => acc + (set?.size ?? 0), 0);
  }, [selectedFilters]);

  const handleFilterChange = (key: string, vals: Set<string> | null) => {
    setSelectedFilters((prev) => ({ ...prev, [key]: vals }));
  };

  const totals = useMemo(() => {
    let self = 0;
    let cms = 0;
    let actual = 0;
    let tierDiffT6T0 = 0;
    for (const item of filteredItems) {
      self += item.buyerPaidSelf ?? 0;
      cms += item.sellerPaidSystem ?? 0;
      actual += item.buyerPaidActual ?? 0;
      tierDiffT6T0 += item.tierDiffT6T0 ?? 0;
    }
    return { self, cms, actual, tierDiffT6T0, clActualSelf: actual - self, clSelfCms: self - cms };
  }, [filteredItems]);

  const stickyHeadStyle = { position: "sticky", top: 0, zIndex: 30 } as const;
  const stickyTotalStyle = { position: "sticky", top: 42, zIndex: 20 } as const;

  return (
    <div className="flex flex-col gap-3">
      <div className="flex items-center justify-between gap-3 text-xs text-zinc-600">
        <span>
          Hiển thị <strong>{filteredItems.length}</strong> / <strong>{items.length}</strong> seller
        </span>
        {activeFiltersCount > 0 && (
          <Button
            variant="outline"
            size="sm"
            leftIcon={<Filter className="h-3.5 w-3.5 text-amber-600" />}
            onClick={() => setSelectedFilters({})}
          >
            Xóa bộ lọc ({activeFiltersCount} giá trị)
          </Button>
        )}
      </div>

      <div className="max-h-[72vh] overflow-auto rounded-xl border border-zinc-200/80 bg-white shadow-xs">
        <table className="w-full border-separate border-spacing-0 text-xs">
          <colgroup>
            {COLUMN_WIDTHS.map((w, idx) => (
              <col key={idx} style={{ width: w, minWidth: w }} />
            ))}
          </colgroup>
          <thead>
            <tr style={{ height: 42 }}>
              <th style={stickyHeadStyle} className={HEADER_TH}>
                <div className="flex items-center justify-between gap-1.5">
                  <span>Mã seller</span>
                  <ClFilterDropdown
                    allValues={uniqueValues.sellerId}
                    selectedValues={selectedFilters.sellerId ?? null}
                    onApplyFilter={(vals) => handleFilterChange("sellerId", vals)}
                  />
                </div>
              </th>
              <th style={stickyHeadStyle} className={HEADER_TH}>
                <div className="flex items-center justify-between gap-1.5">
                  <span>Mail seller</span>
                  <ClFilterDropdown
                    allValues={uniqueValues.sellerEmail}
                    selectedValues={selectedFilters.sellerEmail ?? null}
                    onApplyFilter={(vals) => handleFilterChange("sellerEmail", vals)}
                  />
                </div>
              </th>
              <th style={stickyHeadStyle} className={HEADER_TH_CALC}>
                <div className="flex items-center justify-between gap-1.5">
                  <span>Tự tính</span>
                  <ClFilterDropdown
                    allValues={uniqueValues.buyerPaidSelf}
                    selectedValues={selectedFilters.buyerPaidSelf ?? null}
                    onApplyFilter={(vals) => handleFilterChange("buyerPaidSelf", vals)}
                    isMoney={true}
                  />
                </div>
              </th>
              <th style={stickyHeadStyle} className={HEADER_TH_REPORT}>
                <div className="flex items-center justify-between gap-1.5">
                  <span>CMS</span>
                  <ClFilterDropdown
                    allValues={uniqueValues.sellerPaidSystem}
                    selectedValues={selectedFilters.sellerPaidSystem ?? null}
                    onApplyFilter={(vals) => handleFilterChange("sellerPaidSystem", vals)}
                    isMoney={true}
                  />
                </div>
              </th>
              <th style={stickyHeadStyle} className={HEADER_TH_CALC}>
                <div className="flex items-center justify-between gap-1.5">
                  <span>Thực tế</span>
                  <ClFilterDropdown
                    allValues={uniqueValues.buyerPaidActual}
                    selectedValues={selectedFilters.buyerPaidActual ?? null}
                    onApplyFilter={(vals) => handleFilterChange("buyerPaidActual", vals)}
                    isMoney={true}
                  />
                </div>
              </th>
              <th style={stickyHeadStyle} className={HEADER_TH_CALC}>
                <div className="flex items-center justify-between gap-1.5">
                  <span>CL Thực tế - Tự tính</span>
                  <ClFilterDropdown
                    allValues={uniqueValues.clActualSelf}
                    selectedValues={selectedFilters.clActualSelf ?? null}
                    onApplyFilter={(vals) => handleFilterChange("clActualSelf", vals)}
                  />
                </div>
              </th>
              <th style={stickyHeadStyle} className={HEADER_TH_CALC}>
                <div className="flex items-center justify-between gap-1.5">
                  <span>CL Tự tính - CMS</span>
                  <ClFilterDropdown
                    allValues={uniqueValues.clSelfCms}
                    selectedValues={selectedFilters.clSelfCms ?? null}
                    onApplyFilter={(vals) => handleFilterChange("clSelfCms", vals)}
                  />
                </div>
              </th>
              <th style={stickyHeadStyle} className={HEADER_TH_CALC}>
                <div className="flex items-center justify-between gap-1.5">
                  <span>Lệch T6 - T0</span>
                  <ClFilterDropdown
                    allValues={uniqueValues.tierDiffT6T0}
                    selectedValues={selectedFilters.tierDiffT6T0 ?? null}
                    onApplyFilter={(vals) => handleFilterChange("tierDiffT6T0", vals)}
                    isMoney={true}
                  />
                </div>
              </th>
              <th style={stickyHeadStyle} className={HEADER_TH}>
                <div className="flex items-center justify-between gap-1.5">
                  <span>Ghi chú</span>
                  <ClFilterDropdown
                    allValues={uniqueValues.note}
                    selectedValues={selectedFilters.note ?? null}
                    onApplyFilter={(vals) => handleFilterChange("note", vals)}
                  />
                </div>
              </th>
            </tr>

            {/* Hàng TỔNG CỘNG đặt dưới Header (Top Sticky Row 2) */}
            <tr className="bg-amber-100 font-bold border-b border-zinc-300 text-slate-900">
              <td style={stickyTotalStyle} className={cellCls("bg-amber-100 font-bold text-slate-900")}>TỔNG CỘNG</td>
              <td style={stickyTotalStyle} className={cellCls("bg-amber-100 font-bold text-slate-900")}>{""}</td>
              <td style={stickyTotalStyle} className={cellCls("bg-amber-100 font-bold text-slate-900 font-mono text-right")}>{fmtNum(totals.self)}</td>
              <td style={stickyTotalStyle} className={cellCls("bg-amber-100 font-bold text-slate-900 font-mono text-right")}>{fmtNum(totals.cms)}</td>
              <td style={stickyTotalStyle} className={cellCls("bg-amber-100 font-bold text-slate-900 font-mono text-right")}>{fmtNum(totals.actual)}</td>
              <td style={stickyTotalStyle} className={cellCls("bg-amber-100 font-bold text-slate-900 font-mono text-right " + diffCls(totals.clActualSelf))}>
                {fmtDiff(totals.clActualSelf)}
              </td>
              <td style={stickyTotalStyle} className={cellCls("bg-amber-100 font-bold text-slate-900 font-mono text-right " + diffCls(totals.clSelfCms))}>
                {fmtDiff(totals.clSelfCms)}
              </td>
              <td style={stickyTotalStyle} className={cellCls("bg-amber-100 font-bold text-slate-900 font-mono text-right")}>{fmtNum(totals.tierDiffT6T0)}</td>
              <td style={stickyTotalStyle} className={cellCls("bg-amber-100 font-bold text-slate-900")}>{""}</td>
            </tr>
          </thead>
          <tbody className="divide-y divide-zinc-100">
            {filteredItems.map((s, idx) => {
              const bg = idx % 2 === 0 ? "bg-white" : "bg-orange-50/30";
              const self = s.buyerPaidSelf ?? 0;
              const cms = s.sellerPaidSystem ?? 0;
              const actual = s.buyerPaidActual ?? 0;
              const clActualSelf = actual - self;
              const clSelfCms = self - cms;
              const tierDiff = s.tierDiffT6T0 ?? 0;

              return (
                <tr key={s.sellerId ?? idx} className="hover:bg-orange-50/60 transition-colors">
                  <td className={cellCls(bg) + " font-mono font-medium"}>{s.sellerId ?? "—"}</td>
                  <td className={cellCls(bg)}>{s.sellerEmail ?? "—"}</td>
                  <td className={cellCls(bg) + " font-mono text-right"}>{fmtNum(self)}</td>
                  <td className={cellCls(bg) + " font-mono text-right"}>{fmtNum(cms)}</td>
                  <td className={cellCls(bg) + " font-mono text-right"}>{fmtNum(actual)}</td>
                  <td className={cellCls(bg) + " font-mono text-right " + diffCls(clActualSelf)}>{fmtDiff(clActualSelf)}</td>
                  <td className={cellCls(bg) + " font-mono text-right " + diffCls(clSelfCms)}>{fmtDiff(clSelfCms)}</td>
                  <td className={cellCls(bg) + " font-mono text-right " + (Math.abs(tierDiff) >= 0.005 ? " font-bold text-slate-900" : "")}>{fmtNum(tierDiff)}</td>
                  <td className={noteCellCls(bg)}>
                    <NoteCell
                      sellerId={s.sellerId}
                      note={s.note ?? ""}
                      onSave={onSaveNote}
                    />
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
    </div>
  );
}

function NoteCell({
  sellerId,
  note,
  onSave,
}: {
  sellerId: string | null;
  note: string;
  onSave: (sellerId: string, note: string) => void;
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

  if (sellerId == null) {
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
      onSave(sellerId, trimmed);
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
          aria-label={`Ghi chú cho seller ${sellerId}`}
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
        onClick={startEdit}
        title="Sửa ghi chú"
        aria-label={`Sửa ghi chú cho seller ${sellerId}`}
        className="shrink-0 rounded-lg p-1 text-zinc-400 opacity-0 transition-all hover:bg-zinc-100 hover:text-zinc-700 focus:opacity-100 group-hover:opacity-100"
      >
        ✎
      </button>
    </div>
  );
}

function cellCls(bg: string): string {
  return "border-r border-b border-zinc-200 px-3 py-2 align-top text-xs text-zinc-800 whitespace-nowrap " + bg;
}

function noteCellCls(bg: string): string {
  return "border-r border-b border-zinc-200 px-3 py-2 align-top text-xs text-zinc-800 whitespace-normal " + bg;
}

function fmtNum(n: number | null | undefined): string {
  if (n == null) return "—";
  return n.toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}

function fmtDiff(n: number): string {
  if (Math.abs(n) < 0.005) return "—";
  const s = Math.abs(n).toLocaleString("en-US", {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  });
  return n > 0 ? "+" + s : "-" + s;
}

function diffCls(n: number): string {
  return Math.abs(n) < 0.005 ? "text-zinc-500" : "text-red-600 font-bold";
}
