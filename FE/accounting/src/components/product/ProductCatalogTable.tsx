"use client";

import {
  buildPriceColumns,
  visiblePriceRows,
  type PriceColumn,
} from "@/features/product/lib/columns";
import type {
  CatalogColumns,
  ProductGroup,
  ProductRow,
} from "@/features/product/schemas/product-schema";
import { ID_COLS, ProductCatalogHeader } from "./ProductCatalogHeader";
import { ProductCatalogSummaryRow } from "./ProductCatalogSummaryRow";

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

/** Component Bảng Catalog sản phẩm với thiết kế dính (sticky headers & sticky left columns) khoá cứng vị trí. */
export function ProductCatalogTable({
  groups,
  columns,
  expandedKey,
  onToggle,
  variants,
  variantsLoading,
  showApplyWindow = false,
}: Props) {
  const priceCols = buildPriceColumns(columns, visiblePriceRows(groups, variants));
  const spans = groupSpans(priceCols);
  const totalCols = ID_COLS.length + priceCols.length + (showApplyWindow ? 1 : 0);
  const groupStart = priceCols.map((c, i) => i === 0 || priceCols[i - 1]?.group !== c.group);

  return (
    <div className="max-h-[72vh] overflow-auto rounded-xl border border-zinc-200/80 bg-white shadow-xs">
      <table className="w-max border-separate border-spacing-0 text-xs table-fixed">
        <colgroup>
          {ID_COLS.map((c) => (
            <col key={c.key} style={{ width: c.width, minWidth: c.width, maxWidth: c.width }} />
          ))}
          {priceCols.map((c) => (
            <col key={c.key} style={{ width: 84, minWidth: 84 }} />
          ))}
          {showApplyWindow ? <col style={{ width: 150, minWidth: 150 }} /> : null}
        </colgroup>
        <ProductCatalogHeader
          priceCols={priceCols}
          spans={spans}
          groupStart={groupStart}
          showApplyWindow={showApplyWindow}
        />
        <tbody className="divide-y divide-zinc-100">
          {groups.flatMap((g) => {
            const rows = g.rows.length > 0 ? g.rows : [emptyRow()];
            return rows.map((row, idx) => {
              const key = rowKey(g.shortcode, row);
              const isOpen = expandedKey === key && row.locationId != null;
              return (
                <ProductCatalogSummaryRow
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
