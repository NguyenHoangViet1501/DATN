"use client";

import {
  buildSupplierColumns,
  supplierGroupSpans,
  visibleSupplierRows,
} from "@/features/supplier-price/lib/supplier-columns";
import type {
  SupplierCatalogColumns,
  SupplierPriceGroup,
  SupplierPriceRow,
} from "@/features/supplier-price/schemas/supplier-catalog-schema";
import { ID_COLS, ProductCatalogHeader } from "./ProductCatalogHeader";
import { ProductCatalogSummaryRow } from "./ProductCatalogSummaryRow";

export function supplierRowKey(shortcode: string, row: SupplierPriceRow): string {
  return `${shortcode}|${row.size}|${row.locationId ?? ""}`;
}

interface Props {
  groups: SupplierPriceGroup[];
  columns: SupplierCatalogColumns;
  expandedKey: string | null;
  onToggle: (shortcode: string, size: string, locationId: string) => void;
  variants: SupplierPriceRow[] | undefined;
  variantsLoading: boolean;
}

/**
 * Bảng giá TRẢ SUP — dùng CHUNG khung hiển thị với bảng giá xưởng ({@link ProductCatalogHeader} +
 * {@link ProductCatalogSummaryRow}: 6 cột định danh sticky, header 2 tầng, bung dòng xem SKU). Chỉ
 * khác bộ cột giá: Base (mã sup, weight, blank price) · Phí mặt in · Dịch vụ thêm · Shipping.
 *
 * <p>KHÔNG hiện cột đợt áp dụng — giống tab giá xưởng: bảng luôn là ảnh chụp giá của ĐÚNG một mốc
 * ngày (bộ lọc "Giá ngày", để trống = hôm nay), nên hiển thị thêm ngày của từng dòng chỉ gây nhiễu.
 * Cột đó chỉ có ở tab khuyến mãi vì KM mỗi SKU một cửa sổ riêng.
 */
export function SupplierPriceTable({
  groups,
  columns,
  expandedKey,
  onToggle,
  variants,
  variantsLoading,
}: Props) {
  const priceCols = buildSupplierColumns(columns, visibleSupplierRows(groups, variants));
  const spans = supplierGroupSpans(priceCols);
  const totalCols = ID_COLS.length + priceCols.length;
  const groupStart = priceCols.map((c, i) => i === 0 || priceCols[i - 1]?.group !== c.group);

  return (
    <div className="max-h-[72vh] overflow-auto rounded-xl border border-zinc-200/80 bg-white shadow-xs">
      <table className="w-max table-fixed border-separate border-spacing-0 text-xs">
        <colgroup>
          {ID_COLS.map((c) => (
            <col key={c.key} style={{ width: c.width, minWidth: c.width, maxWidth: c.width }} />
          ))}
          {priceCols.map((c) => (
            <col key={c.key} style={{ width: 84, minWidth: 84 }} />
          ))}
        </colgroup>
        <ProductCatalogHeader
          priceCols={priceCols}
          spans={spans}
          groupStart={groupStart}
          showApplyWindow={false}
        />
        <tbody className="divide-y divide-zinc-100">
          {groups.flatMap((g) =>
            g.rows.map((row, idx) => {
              const key = supplierRowKey(g.shortcode, row);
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
                  showApplyWindow={false}
                  variants={isOpen ? variants : undefined}
                  variantsLoading={isOpen && variantsLoading}
                  onToggle={() => onToggle(g.shortcode, row.size, row.locationId ?? "")}
                />
              );
            }),
          )}
        </tbody>
      </table>
    </div>
  );
}
