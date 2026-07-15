"use client";

import { type CSSProperties, useEffect, useMemo, useRef, useState } from "react";
import type { SellerSummary } from "@/features/revenue/schemas/reconciliation-schema";
import { ClFilterDropdown } from "./CheckDetailTable";

const HEADER_TH =
  "border-r border-b border-zinc-300 bg-zinc-100 px-3 py-2 text-left font-semibold whitespace-nowrap";
const HEADER_TH_REPORT =
  "border-r border-b border-amber-300 bg-amber-100 px-3 py-2 text-left font-semibold whitespace-nowrap";
const HEADER_TH_CALC =
  "border-r border-b border-emerald-300 bg-emerald-100 px-3 py-2 text-left font-semibold whitespace-nowrap";

export function SellerSummaryTable({
  items,
  onSaveNote,
}: {
  items: readonly SellerSummary[];
  /** Lưu ghi chú cho seller (gọi khi rời ô input nếu nội dung đổi). */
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
    // CL có dấu (net): tổng = tổng thực tế − tổng tính (đơn payment lớn/nhỏ hơn lúc tính bù trừ nhau).
    return { self, cms, actual, tierDiffT6T0, clActualSelf: actual - self, clSelfCms: self - cms };
  }, [filteredItems]);

  // Tập NGÀY (union) tăng dần từ TẤT CẢ seller → cột giá theo ngày cố định (không đổi khi lọc dòng).
  const days = useMemo(() => {
    const set = new Set<string>();
    for (const s of items) {
      for (const d of Object.keys(s.dailySelf ?? {})) {
        set.add(d);
      }
    }
    return Array.from(set).sort();
  }, [items]);

  // Tổng theo ngày trên tập ĐÃ LỌC (khớp dòng TỔNG CỘNG).
  const dayTotals = useMemo(() => {
    const out: Record<string, number> = {};
    for (const s of filteredItems) {
      for (const [d, v] of Object.entries(s.dailySelf ?? {})) {
        out[d] = (out[d] ?? 0) + (v ?? 0);
      }
    }
    return out;
  }, [filteredItems, days]);

  // Bề rộng cố định (px) + offset ghim trái cho 9 cột trái (đến Ghi chú). Cột ngày (DAY_W) scroll.
  const LW = {
    sellerId: 120,
    email: 220,
    self: 100,
    cms: 100,
    actual: 100,
    // 3 cột chênh lệch: nới rộng để tiêu đề dài + icon bộ lọc không bị cắt.
    clAS: 185,
    clSC: 170,
    tier: 135,
    note: 240,
  } as const;
  const L = {
    sellerId: 0,
    email: LW.sellerId,
    self: LW.sellerId + LW.email,
    cms: LW.sellerId + LW.email + LW.self,
    actual: LW.sellerId + LW.email + LW.self + LW.cms,
    clAS: LW.sellerId + LW.email + LW.self + LW.cms + LW.actual,
    clSC: LW.sellerId + LW.email + LW.self + LW.cms + LW.actual + LW.clAS,
    tier: LW.sellerId + LW.email + LW.self + LW.cms + LW.actual + LW.clAS + LW.clSC,
    note: LW.sellerId + LW.email + LW.self + LW.cms + LW.actual + LW.clAS + LW.clSC + LW.tier,
  } as const;
  const DAY_W = 110; // bề rộng cột ngày khi PHẢI scroll (≥3 ngày)
  const leftTotalW = L.note + LW.note;
  const tableWidth = leftTotalW + days.length * DAY_W;
  // Luật: ≤2 cột ngày → bảng lấp đầy 100% khung (cột ngày tự chia, KHÔNG scroll); ≥3 cột ngày →
  // width cố định (cột ngày = DAY_W) > khung → scroll ngang. 0 ngày → giữ đúng bề rộng cột trái.
  const dayFit = days.length >= 1 && days.length <= 2;
  const tableStyleWidth: number | string =
    days.length === 0 ? leftTotalW : dayFit ? "100%" : tableWidth;

  // Style ghim: header (top) / hàng tổng (top:36) / body; cột trái thêm left để ghim ngang.
  const hLeft = (left: number): CSSProperties => ({ position: "sticky", top: 0, left, zIndex: 50 });
  const hTop: CSSProperties = { position: "sticky", top: 0, zIndex: 40 };
  const tLeft = (left: number): CSSProperties => ({
    position: "sticky",
    top: 36,
    left,
    zIndex: 45,
  });
  const tTop: CSSProperties = { position: "sticky", top: 36, zIndex: 35 };
  const bLeft = (left: number): CSSProperties => ({ position: "sticky", left, zIndex: 20 });
  /** Nhãn cột ngày: ISO "yyyy-MM-dd" → "dd/MM". */
  const dayLabel = (d: string) => {
    const p = d.split("-");
    return p.length === 3 ? `${p[2]}/${p[1]}` : d;
  };

  return (
    <div className="flex flex-col gap-2">
      <div className="flex items-center gap-3 text-xs text-zinc-600">
        <span>
          Tổng số: <strong>{filteredItems.length}</strong> / {items.length} seller
        </span>
        {activeFiltersCount > 0 && (
          <button
            type="button"
            onClick={() => setSelectedFilters({})}
            className="text-red-600 hover:text-red-800 font-semibold underline"
          >
            Xoá bộ lọc ({activeFiltersCount} giá trị)
          </button>
        )}
      </div>

      <div className="max-h-[70vh] overflow-auto rounded-md border border-zinc-200">
        <table
          className="border-separate border-spacing-0 text-xs"
          style={{ tableLayout: "fixed", width: tableStyleWidth }}
        >
          <colgroup>
            <col style={{ width: LW.sellerId }} />
            <col style={{ width: LW.email }} />
            <col style={{ width: LW.self }} />
            <col style={{ width: LW.cms }} />
            <col style={{ width: LW.actual }} />
            <col style={{ width: LW.clAS }} />
            <col style={{ width: LW.clSC }} />
            <col style={{ width: LW.tier }} />
            <col style={{ width: LW.note }} />
            {/* ≤2 ngày (dayFit): cột ngày KHÔNG đặt width → table-layout fixed chia đều phần rộng còn
                lại → lấp đầy khung, không chừa khoảng phải, không scroll. ≥3 ngày: cột ngày = DAY_W
                cố định, tổng vượt khung → scroll ngang; cột trái vẫn ghim. */}
            {days.map((d) => (
              <col key={d} style={dayFit ? undefined : { width: DAY_W }} />
            ))}
          </colgroup>
          <thead>
            <tr style={{ height: 36 }}>
              <th style={hLeft(L.sellerId)} className={HEADER_TH}>
                <div className="flex items-center justify-between gap-1.5">
                  <span>Mã seller</span>
                  <ClFilterDropdown
                    allValues={uniqueValues.sellerId}
                    selectedValues={selectedFilters.sellerId ?? null}
                    onApplyFilter={(vals) => handleFilterChange("sellerId", vals)}
                  />
                </div>
              </th>
              <th style={hLeft(L.email)} className={HEADER_TH}>
                <div className="flex items-center justify-between gap-1.5">
                  <span>Mail seller</span>
                  <ClFilterDropdown
                    allValues={uniqueValues.sellerEmail}
                    selectedValues={selectedFilters.sellerEmail ?? null}
                    onApplyFilter={(vals) => handleFilterChange("sellerEmail", vals)}
                  />
                </div>
              </th>
              <th style={hLeft(L.self)} className={HEADER_TH_CALC}>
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
              <th style={hLeft(L.cms)} className={HEADER_TH_REPORT}>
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
              <th style={hLeft(L.actual)} className={HEADER_TH_CALC}>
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
              <th style={hLeft(L.clAS)} className={HEADER_TH_CALC}>
                <div className="flex items-center justify-between gap-1.5">
                  <span>CL Thực tế - Tự tính</span>
                  <ClFilterDropdown
                    allValues={uniqueValues.clActualSelf}
                    selectedValues={selectedFilters.clActualSelf ?? null}
                    onApplyFilter={(vals) => handleFilterChange("clActualSelf", vals)}
                  />
                </div>
              </th>
              <th style={hLeft(L.clSC)} className={HEADER_TH_CALC}>
                <div className="flex items-center justify-between gap-1.5">
                  <span>CL Tự tính - CMS</span>
                  <ClFilterDropdown
                    allValues={uniqueValues.clSelfCms}
                    selectedValues={selectedFilters.clSelfCms ?? null}
                    onApplyFilter={(vals) => handleFilterChange("clSelfCms", vals)}
                  />
                </div>
              </th>
              <th style={hLeft(L.tier)} className={HEADER_TH_CALC}>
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
              <th style={{ ...hLeft(L.note), zIndex: 55 }} className={HEADER_TH}>
                <div className="flex items-center justify-between gap-1.5">
                  <span>Ghi chú</span>
                  <ClFilterDropdown
                    allValues={uniqueValues.note}
                    selectedValues={selectedFilters.note ?? null}
                    onApplyFilter={(vals) => handleFilterChange("note", vals)}
                  />
                </div>
              </th>
              {/* Cột giá THEO NGÀY (tự tính) — không có bộ lọc; scroll ngang. */}
              {days.map((d) => (
                <th key={d} style={hTop} className={HEADER_TH_CALC + " text-right"}>
                  {dayLabel(d)}
                </th>
              ))}
            </tr>
            {/* Dòng TỔNG CỘNG */}
            <tr className="bg-yellow-100 font-bold border-b border-zinc-300 text-zinc-900">
              <td style={tLeft(L.sellerId)} className={cellCls("bg-yellow-100 font-bold text-zinc-900")}>TỔNG CỘNG</td>
              <td style={tLeft(L.email)} className={cellCls("bg-yellow-100 font-bold text-zinc-900")}>{""}</td>
              <td style={tLeft(L.self)} className={cellCls("bg-yellow-100 font-bold text-zinc-900")}>{fmtNum(totals.self)}</td>
              <td style={tLeft(L.cms)} className={cellCls("bg-yellow-100 font-bold text-zinc-900")}>{fmtNum(totals.cms)}</td>
              <td style={tLeft(L.actual)} className={cellCls("bg-yellow-100 font-bold text-zinc-900")}>{fmtNum(totals.actual)}</td>
              <td style={tLeft(L.clAS)} className={cellCls("bg-yellow-100 font-bold text-zinc-900 " + diffCls(totals.clActualSelf))}>
                {fmtDiff(totals.clActualSelf)}
              </td>
              <td style={tLeft(L.clSC)} className={cellCls("bg-yellow-100 font-bold text-zinc-900 " + diffCls(totals.clSelfCms))}>
                {fmtDiff(totals.clSelfCms)}
              </td>
              <td style={tLeft(L.tier)} className={cellCls("bg-yellow-100 font-bold text-zinc-900")}>{fmtNum(totals.tierDiffT6T0)}</td>
              <td style={{ ...tLeft(L.note), zIndex: 46 }} className={cellCls("bg-yellow-100 font-bold text-zinc-900")}>{""}</td>
              {days.map((d) => (
                <td key={d} style={tTop} className={cellCls("bg-yellow-100 font-bold text-zinc-900") + " text-right"}>
                  {dayTotals[d] ? fmtNum(dayTotals[d]) : ""}
                </td>
              ))}
            </tr>
          </thead>
          <tbody>

            {/* Dữ liệu từng Seller */}
            {filteredItems.map((s, idx) => {
              // Nền ĐỤC (không alpha) cho các cột ghim trái không bị lộ nội dung cuộn phía sau.
              const bg = idx % 2 === 0 ? "bg-white" : "bg-zinc-50";
              const self = s.buyerPaidSelf ?? 0;
              const cms = s.sellerPaidSystem ?? 0;
              const actual = s.buyerPaidActual ?? 0;
              const clActualSelf = actual - self;
              const clSelfCms = self - cms;
              const tierDiff = s.tierDiffT6T0 ?? 0;

              return (
                <tr key={s.sellerId ?? idx}>
                  <td style={bLeft(L.sellerId)} className={cellCls(bg) + " font-mono"}>{s.sellerId ?? "—"}</td>
                  <td style={bLeft(L.email)} className={cellCls(bg)}>{s.sellerEmail ?? "—"}</td>
                  <td style={bLeft(L.self)} className={cellCls(bg)}>{fmtNum(self)}</td>
                  <td style={bLeft(L.cms)} className={cellCls(bg)}>{fmtNum(cms)}</td>
                  <td style={bLeft(L.actual)} className={cellCls(bg)}>{fmtNum(actual)}</td>
                  <td style={bLeft(L.clAS)} className={cellCls(bg) + " " + diffCls(clActualSelf)}>{fmtDiff(clActualSelf)}</td>
                  <td style={bLeft(L.clSC)} className={cellCls(bg) + " " + diffCls(clSelfCms)}>{fmtDiff(clSelfCms)}</td>
                  <td style={bLeft(L.tier)} className={cellCls(bg) + (Math.abs(tierDiff) >= 0.005 ? " font-bold text-zinc-900" : "")}>{fmtNum(tierDiff)}</td>
                  <td style={{ ...bLeft(L.note), zIndex: 21 }} className={noteCellCls(bg)}>
                    <NoteCell
                      sellerId={s.sellerId}
                      note={s.note ?? ""}
                      onSave={onSaveNote}
                    />
                  </td>
                  {days.map((d) => {
                    const v = s.dailySelf?.[d];
                    return (
                      <td key={d} className={cellCls(bg) + " text-right"}>
                        {v == null ? "" : fmtNum(v)}
                      </td>
                    );
                  })}
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
    </div>
  );
}

/**
 * Ô ghi chú có 2 chế độ:
 * - Xem: hiện text (tự xuống dòng) + nút bút chì để sửa.
 * - Sửa: textarea rộng gần hết cột, cao tự co theo nội dung, kèm nút ✓ (lưu) và ✕ (huỷ).
 *
 * Chỉ gọi onSave khi nội dung thay đổi so với giá trị gốc. Seller không có sellerId thì không cho
 * sửa (không có khoá để lưu).
 */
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

  // Tự co chiều cao textarea theo nội dung mỗi khi vào chế độ sửa hoặc gõ.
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
          className="min-h-[2rem] min-w-0 flex-1 resize-none overflow-hidden break-words rounded border border-brand-navy bg-white px-1.5 py-1 leading-snug text-zinc-700 focus:outline-none"
        />
        <button
          type="button"
          onClick={save}
          title="Lưu (Ctrl+Enter)"
          aria-label="Lưu ghi chú"
          className="shrink-0 rounded p-1 text-emerald-600 hover:bg-emerald-50"
        >
          <CheckIcon />
        </button>
        <button
          type="button"
          onClick={cancel}
          title="Huỷ (Esc)"
          aria-label="Huỷ sửa ghi chú"
          className="shrink-0 rounded p-1 text-red-500 hover:bg-red-50"
        >
          <CloseIcon />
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
        onClick={startEdit}
        title="Sửa ghi chú"
        aria-label={`Sửa ghi chú cho seller ${sellerId}`}
        className="shrink-0 rounded p-1 text-zinc-400 opacity-0 transition-opacity hover:bg-zinc-100 hover:text-zinc-600 focus:opacity-100 group-hover:opacity-100"
      >
        <PencilIcon />
      </button>
    </div>
  );
}

function PencilIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M12 20h9" />
      <path d="M16.5 3.5a2.121 2.121 0 0 1 3 3L7 19l-4 1 1-4Z" />
    </svg>
  );
}

function CheckIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M20 6 9 17l-5-5" />
    </svg>
  );
}

function CloseIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M18 6 6 18M6 6l12 12" />
    </svg>
  );
}

function cellCls(bg: string): string {
  return "border-r border-b border-zinc-100 px-3 py-2 align-top text-zinc-700 whitespace-nowrap " + bg;
}

/** Cột ghi chú: rộng cố định 260px (text wrap vừa bề rộng này → cao xuống, không kéo giãn cột). */
function noteCellCls(bg: string): string {
  return "w-[260px] border-r border-b border-zinc-100 px-3 py-2 align-top text-zinc-700 whitespace-normal " + bg;
}

function fmtNum(n: number | null | undefined): string {
  if (n == null) return "—";
  return n.toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}

/** Hiển thị chênh lệch CÓ DẤU (+/−) để biết payment lớn hơn hay nhỏ hơn lúc tính; ~0 → "—". */
function fmtDiff(n: number): string {
  if (Math.abs(n) < 0.005) return "—";
  const s = Math.abs(n).toLocaleString("en-US", {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  });
  return n > 0 ? "+" + s : "-" + s;
}

/** ~0 → xám; có lệch (≠0) → đỏ (dung sai 0, đồng bộ tab chi tiết). */
function diffCls(n: number): string {
  return Math.abs(n) < 0.005 ? "text-zinc-500" : "text-red-600 font-semibold";
}
