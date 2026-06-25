"use client";

import { useEffect, useMemo, useRef, useState } from "react";
import type { SellerSummary } from "@/features/revenue/schemas/reconciliation-schema";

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
  const totals = useMemo(() => {
    let self = 0;
    let cms = 0;
    let actual = 0;
    let tierDiffT6T0 = 0;
    for (const item of items) {
      self += item.buyerPaidSelf ?? 0;
      cms += item.sellerPaidSystem ?? 0;
      actual += item.buyerPaidActual ?? 0;
      tierDiffT6T0 += item.tierDiffT6T0 ?? 0;
    }
    // CL có dấu (net): tổng = tổng thực tế − tổng tính (đơn payment lớn/nhỏ hơn lúc tính bù trừ nhau).
    return { self, cms, actual, tierDiffT6T0, clActualSelf: actual - self, clSelfCms: self - cms };
  }, [items]);

  const stickyHeadStyle = { position: "sticky", top: 0, zIndex: 30 } as const;
  const stickyTotalStyle = { position: "sticky", top: 36, zIndex: 20 } as const;

  return (
    <div className="max-h-[70vh] overflow-auto rounded-md border border-zinc-200">
      <table className="w-full border-separate border-spacing-0 text-xs">
        <thead>
          <tr style={{ height: 36 }}>
            <th style={stickyHeadStyle} className={HEADER_TH}>Mã seller</th>
            <th style={stickyHeadStyle} className={HEADER_TH}>Mail seller</th>
            <th style={stickyHeadStyle} className={HEADER_TH_CALC}>Tự tính</th>
            <th style={stickyHeadStyle} className={HEADER_TH_REPORT}>CMS</th>
            <th style={stickyHeadStyle} className={HEADER_TH_CALC}>Thực tế</th>
            <th style={stickyHeadStyle} className={HEADER_TH_CALC}>CL Thực tế - Tự tính</th>
            <th style={stickyHeadStyle} className={HEADER_TH_CALC}>CL Tự tính - CMS</th>
            <th style={stickyHeadStyle} className={HEADER_TH_CALC}>Lệch T6 - T0</th>
            <th style={stickyHeadStyle} className={HEADER_TH + " w-[260px]"}>Ghi chú</th>
          </tr>
          {/* Dòng TỔNG CỘNG */}
          <tr className="bg-yellow-100 font-bold border-b border-zinc-300 text-zinc-900">
            <td style={stickyTotalStyle} className={cellCls("bg-yellow-100 font-bold text-zinc-900")}>TỔNG CỘNG</td>
            <td style={stickyTotalStyle} className={cellCls("bg-yellow-100 font-bold text-zinc-900")}>{""}</td>
            <td style={stickyTotalStyle} className={cellCls("bg-yellow-100 font-bold text-zinc-900")}>{fmtNum(totals.self)}</td>
            <td style={stickyTotalStyle} className={cellCls("bg-yellow-100 font-bold text-zinc-900")}>{fmtNum(totals.cms)}</td>
            <td style={stickyTotalStyle} className={cellCls("bg-yellow-100 font-bold text-zinc-900")}>{fmtNum(totals.actual)}</td>
            <td style={stickyTotalStyle} className={cellCls("bg-yellow-100 font-bold text-zinc-900 " + diffCls(totals.clActualSelf))}>
              {fmtDiff(totals.clActualSelf)}
            </td>
            <td style={stickyTotalStyle} className={cellCls("bg-yellow-100 font-bold text-zinc-900 " + diffCls(totals.clSelfCms))}>
              {fmtDiff(totals.clSelfCms)}
            </td>
            <td style={stickyTotalStyle} className={cellCls("bg-yellow-100 font-bold text-zinc-900")}>{fmtNum(totals.tierDiffT6T0)}</td>
            <td style={stickyTotalStyle} className={cellCls("bg-yellow-100 font-bold text-zinc-900")}>{""}</td>
          </tr>
        </thead>
        <tbody>

          {/* Dữ liệu từng Seller */}
          {items.map((s, idx) => {
            const bg = idx % 2 === 0 ? "bg-white" : "bg-zinc-50/50";
            const self = s.buyerPaidSelf ?? 0;
            const cms = s.sellerPaidSystem ?? 0;
            const actual = s.buyerPaidActual ?? 0;
            const clActualSelf = actual - self;
            const clSelfCms = self - cms;
            const tierDiff = s.tierDiffT6T0 ?? 0;

            return (
              <tr key={s.sellerId ?? idx} className="hover:bg-zinc-50/70">
                <td className={cellCls(bg) + " font-mono"}>{s.sellerId ?? "—"}</td>
                <td className={cellCls(bg)}>{s.sellerEmail ?? "—"}</td>
                <td className={cellCls(bg)}>{fmtNum(self)}</td>
                <td className={cellCls(bg)}>{fmtNum(cms)}</td>
                <td className={cellCls(bg)}>{fmtNum(actual)}</td>
                <td className={cellCls(bg) + " " + diffCls(clActualSelf)}>{fmtDiff(clActualSelf)}</td>
                <td className={cellCls(bg) + " " + diffCls(clSelfCms)}>{fmtDiff(clSelfCms)}</td>
                <td className={cellCls(bg) + (Math.abs(tierDiff) >= 0.005 ? " font-bold text-zinc-900" : "")}>{fmtNum(tierDiff)}</td>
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
