"use client";

import type { CSSProperties, ReactNode } from "react";
import { buildPriceColumns, type PriceColumn } from "@/features/product/lib/columns";
import type {
  CatalogColumns,
  ProductGroup,
  ProductRow,
} from "@/features/product/schemas/product-schema";

interface IdCol {
  key: string;
  label: string;
  width: number;
}

const ID_COLS: IdCol[] = [
  { key: "category", label: "Category", width: 130 },
  { key: "product", label: "Product", width: 230 },
  { key: "size", label: "Size", width: 70 },
  { key: "color", label: "Color", width: 110 },
  { key: "shortcode", label: "Short code", width: 140 },
  { key: "location", label: "Location", width: 150 },
];
// Offset trái luỹ kế để sticky 6 cột định danh (box-border nên width = full box).
const ID_LEFT: number[] = ID_COLS.map((_, i) =>
  ID_COLS.slice(0, i).reduce((sum, col) => sum + col.width, 0),
);
const HEADER_H = 32; // px, mỗi hàng header

/** Khoá 1 dòng summary = (shortcode, size, location) — đơn vị expand. */
export function rowKey(shortcode: string, row: ProductRow): string {
  return `${shortcode}|${row.size ?? ""}|${row.locationId ?? ""}`;
}

interface Props {
  groups: ProductGroup[];
  columns: CatalogColumns;
  expandedKey: string | null;
  onToggle: (shortcode: string, size: string, locationId: string) => void;
  variants: ProductRow[] | undefined;
  variantsLoading: boolean;
  /** Tab KM: hiện thêm cột "Ngày áp dụng KM" (apply_from→apply_to) ở cuối bảng. */
  showApplyWindow?: boolean;
}

export function ProductCatalogTable({
  groups,
  columns,
  expandedKey,
  onToggle,
  variants,
  variantsLoading,
  showApplyWindow = false,
}: Props) {
  const priceCols = buildPriceColumns(columns);
  const spans = groupSpans(priceCols);
  const totalCols = ID_COLS.length + priceCols.length + (showApplyWindow ? 1 : 0);
  const groupStart = priceCols.map((c, i) => i === 0 || priceCols[i - 1]?.group !== c.group);

  return (
    <div className="max-h-[70vh] overflow-auto rounded-md border border-zinc-200">
      <table className="w-max border-separate border-spacing-0 text-xs">
        <thead>
          <tr>
            {ID_COLS.map((c, i) => (
              <th
                key={c.key}
                rowSpan={2}
                style={idStyle(i, 0)}
                className="sticky z-30 border-r border-b border-zinc-400 bg-zinc-100 px-2 text-left font-semibold"
              >
                {c.label}
              </th>
            ))}
            {spans.map((s) => (
              <th
                key={s.group}
                colSpan={s.span}
                style={{ position: "sticky", top: 0, height: HEADER_H, zIndex: 20 }}
                className="border-r border-b border-l-2 border-zinc-400 bg-zinc-100 px-2 text-center font-semibold whitespace-nowrap"
              >
                {s.group}
              </th>
            ))}
            {showApplyWindow ? (
              <th
                rowSpan={2}
                style={{ position: "sticky", top: 0, zIndex: 20, minWidth: 150 }}
                className="border-r border-b border-l-2 border-zinc-400 bg-zinc-100 px-2 text-center font-semibold whitespace-nowrap"
              >
                Ngày áp dụng KM
              </th>
            ) : null}
          </tr>
          <tr>
            {priceCols.map((c, i) => (
              <th
                key={c.key}
                style={{ position: "sticky", top: HEADER_H, height: HEADER_H, zIndex: 20, minWidth: 84 }}
                className={
                  "border-r border-b border-zinc-400 bg-zinc-50 px-2 font-medium whitespace-nowrap" +
                  (groupStart[i] ? " border-l-2 border-l-zinc-400" : "")
                }
              >
                {c.label}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {groups.flatMap((g) => {
            const rows = g.rows.length > 0 ? g.rows : [emptyRow()];
            return rows.map((row, idx) => {
              const key = rowKey(g.shortcode, row);
              const isOpen = expandedKey === key && row.locationId != null;
              return (
                <SummaryRow
                  key={`${g.shortcode}-${idx}`}
                  group={g}
                  row={row}
                  priceCols={priceCols}
                  groupStart={groupStart}
                  isOpen={isOpen}
                  totalCols={totalCols}
                  showApplyWindow={showApplyWindow}
                  variants={isOpen ? variants : undefined}
                  variantsLoading={isOpen && variantsLoading}
                  onToggle={() =>
                    onToggle(g.shortcode, row.size ?? "", row.locationId ?? "")
                  }
                />
              );
            });
          })}
        </tbody>
      </table>
    </div>
  );
}

function SummaryRow({
  group,
  row,
  priceCols,
  groupStart,
  isOpen,
  totalCols,
  showApplyWindow,
  variants,
  variantsLoading,
  onToggle,
}: {
  group: ProductGroup;
  row: ProductRow;
  priceCols: PriceColumn[];
  groupStart: boolean[];
  isOpen: boolean;
  totalCols: number;
  showApplyWindow: boolean;
  variants: ProductRow[] | undefined;
  variantsLoading: boolean;
  onToggle: () => void;
}) {
  const expandable = row.locationId != null;
  return (
    <>
      <tr
        onClick={expandable ? onToggle : undefined}
        className={expandable ? "cursor-pointer" : ""}
      >
        {idCells(
          {
            category: group.category ?? "",
            product: (
              <span className="font-medium text-brand-navy">
                <span aria-hidden className="mr-1 inline-block w-3 text-zinc-400">
                  {expandable ? (isOpen ? "▼" : "▶") : ""}
                </span>
                {group.productName}
              </span>
            ),
            size: row.size ?? "",
            color: row.color ?? "",
            shortcode: group.shortcode,
            location: row.location ?? "",
          },
          "bg-white",
        )}
        {priceCols.map((c, i) => (
          <td
            key={c.key}
            className={
              "border-r border-b border-zinc-100 bg-white px-2 py-1 text-right whitespace-nowrap" +
              (groupStart[i] ? " border-l-2 border-l-zinc-400" : "")
            }
          >
            {c.get(row)}
          </td>
        ))}
        {showApplyWindow ? (
          <td className="border-r border-b border-l-2 border-zinc-400 bg-white px-2 py-1 text-center whitespace-nowrap text-zinc-600">
            {fmtWindow(row)}
          </td>
        ) : null}
      </tr>

      {isOpen && variantsLoading ? (
        <tr>
          <td colSpan={totalCols} className="bg-amber-50/60 px-3 py-2 text-zinc-500">
            Đang tải SKU chi tiết...
          </td>
        </tr>
      ) : null}

      {isOpen && !variantsLoading
        ? (variants ?? []).map((v, i) => (
            <tr key={`sku-${i}`}>
              {idCells(
                {
                  category: "",
                  product: (
                    <span className="pl-4 font-mono text-[11px] text-zinc-500">{v.sku}</span>
                  ),
                  size: v.size ?? "",
                  color: v.color ?? "",
                  shortcode: "",
                  location: v.location ?? "",
                },
                "bg-amber-50",
              )}
              {priceCols.map((c, i2) => (
                <td
                  key={c.key}
                  className={
                    "border-r border-b border-zinc-100 bg-amber-50 px-2 py-1 text-right whitespace-nowrap" +
                    (groupStart[i2] ? " border-l-2 border-l-zinc-400" : "")
                  }
                >
                  {c.get(v)}
                </td>
              ))}
              {showApplyWindow ? (
                <td className="border-r border-b border-l-2 border-zinc-400 bg-amber-50 px-2 py-1 text-center whitespace-nowrap text-zinc-600">
                  {fmtWindow(v)}
                </td>
              ) : null}
            </tr>
          ))
        : null}

      {isOpen && !variantsLoading && (variants ?? []).length === 0 ? (
        <tr>
          <td colSpan={totalCols} className="bg-amber-50/60 px-3 py-2 text-zinc-500">
            Không có SKU cho dòng này.
          </td>
        </tr>
      ) : null}
    </>
  );
}

/** 6 ô định danh sticky-left, nền đục (che nội dung cuộn ngang phía dưới). */
function idCells(
  values: {
    category: ReactNode;
    product: ReactNode;
    size: ReactNode;
    color: ReactNode;
    shortcode: ReactNode;
    location: ReactNode;
  },
  bgClass: string,
) {
  const order: Array<keyof typeof values> = [
    "category",
    "product",
    "size",
    "color",
    "shortcode",
    "location",
  ];
  return order.map((key, i) => (
    <td
      key={key}
      style={{ position: "sticky", left: ID_LEFT[i], zIndex: 10, minWidth: ID_COLS[i]?.width }}
      className={`border-r border-b border-zinc-200 px-2 py-1 align-top ${bgClass}`}
    >
      {values[key]}
    </td>
  ));
}

function idStyle(i: number, top: number): CSSProperties {
  return {
    position: "sticky",
    left: ID_LEFT[i],
    top,
    zIndex: 30,
    minWidth: ID_COLS[i]?.width,
    width: ID_COLS[i]?.width,
  };
}

function groupSpans(cols: PriceColumn[]): Array<{ group: string; span: number }> {
  const out: Array<{ group: string; span: number }> = [];
  for (const c of cols) {
    const last = out[out.length - 1];
    if (last && last.group === c.group) {
      last.span += 1;
    } else {
      out.push({ group: c.group, span: 1 });
    }
  }
  return out;
}

function emptyRow(): ProductRow {
  return {
    size: "",
    color: "",
    location: "",
    locationId: null,
    sku: null,
    prices: { tiers: {}, sideFees: {}, addons: {}, shipping: {} },
    applyFrom: null,
    applyTo: null,
  };
}

/**
 * Cửa sổ KM: có cả 2 đầu → "dd/mm/yy – dd/mm/yy"; chỉ ngày bắt đầu → "Từ dd/mm/yy"; chỉ hạn cuối →
 * "Đến dd/mm/yy"; không có cửa sổ → "—" (KM không giới hạn ngày).
 */
function fmtWindow(row: ProductRow): string {
  const from = row.applyFrom ? fmtDate(row.applyFrom) : null;
  const to = row.applyTo ? fmtDate(row.applyTo) : null;
  if (from && to) {
    return `${from} – ${to}`;
  }
  if (from) {
    return `Từ ${from}`;
  }
  if (to) {
    return `Đến ${to}`;
  }
  return "—";
}

/** ISO "2026-06-11" → "11/06/26". */
function fmtDate(iso: string): string {
  const [y, m, d] = iso.split("-");
  return y && m && d ? `${d}/${m}/${y.slice(2)}` : iso;
}
