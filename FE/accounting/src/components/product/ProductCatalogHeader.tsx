import type { CSSProperties } from "react";

/**
 * Phần cột mà header cần (khỏi phụ thuộc kiểu dòng) — bảng giá bán và bảng giá trả sup dùng CHUNG
 * header này, chỉ khác bộ cột giá bên trong.
 */
export interface HeaderColumn {
  key: string;
  group: string;
  label: string;
}

export interface IdCol {
  key: string;
  label: string;
  width: number;
}

export const ID_COLS: IdCol[] = [
  { key: "category", label: "Category", width: 130 },
  { key: "product", label: "Product", width: 230 },
  { key: "size", label: "Size", width: 70 },
  { key: "color", label: "Color", width: 110 },
  { key: "shortcode", label: "Short code", width: 140 },
  { key: "location", label: "Location", width: 150 },
];

export const ID_LEFT: number[] = ID_COLS.map((_, i) =>
  ID_COLS.slice(0, i).reduce((sum, col) => sum + col.width, 0),
);

export const HEADER_H = 32;

/** Corner sticky cells khoá cứng minWidth = width = maxWidth để không bao giờ bị co lại khi cuộn. */
export function idStyle(i: number, top: number): CSSProperties {
  const w = ID_COLS[i]?.width ?? 100;
  return {
    position: "sticky",
    left: ID_LEFT[i],
    top,
    zIndex: 40,
    minWidth: w,
    width: w,
    maxWidth: w,
    boxSizing: "border-box",
  };
}

interface ProductCatalogHeaderProps {
  priceCols: ReadonlyArray<HeaderColumn>;
  spans: Array<{ group: string; span: number }>;
  groupStart: boolean[];
  showApplyWindow: boolean;
}

export function ProductCatalogHeader({
  priceCols,
  spans,
  groupStart,
  showApplyWindow,
}: ProductCatalogHeaderProps) {
  return (
    <thead>
      <tr>
        {ID_COLS.map((c, i) => {
          const isLastIdCol = i === ID_COLS.length - 1;
          return (
            <th
              key={c.key}
              rowSpan={2}
              style={idStyle(i, 0)}
              className={
                "sticky z-40 border-b border-zinc-300 bg-slate-100 px-3 text-left font-bold text-slate-800 shadow-2xs " +
                (isLastIdCol ? "border-r-2 border-r-slate-300" : "border-r border-zinc-200")
              }
            >
              <div className="w-full min-w-0 truncate">{c.label}</div>
            </th>
          );
        })}
        {spans.map((s) => (
          <th
            key={s.group}
            colSpan={s.span}
            style={{ position: "sticky", top: 0, height: HEADER_H, zIndex: 30 }}
            className="border-r border-b border-l-2 border-l-slate-300 border-zinc-200 bg-slate-100 px-3 text-center font-bold text-brand-navy whitespace-nowrap shadow-2xs"
          >
            {s.group}
          </th>
        ))}
        {showApplyWindow ? (
          <th
            rowSpan={2}
            style={{ position: "sticky", top: 0, zIndex: 30, minWidth: 150 }}
            className="border-r border-b border-l-2 border-l-slate-300 border-zinc-200 bg-slate-100 px-3 text-center font-bold text-slate-800 whitespace-nowrap shadow-2xs"
          >
            Ngày áp dụng KM
          </th>
        ) : null}
      </tr>
      <tr>
        {priceCols.map((c, i) => (
          <th
            key={c.key}
            style={{ position: "sticky", top: HEADER_H, height: HEADER_H, zIndex: 30, minWidth: 84, width: 84 }}
            className={
              "border-r border-b border-zinc-200 bg-slate-50 px-2 font-semibold text-slate-700 whitespace-nowrap text-center " +
              (groupStart[i] ? "border-l-2 border-l-slate-300" : "")
            }
          >
            {c.label}
          </th>
        ))}
      </tr>
    </thead>
  );
}
