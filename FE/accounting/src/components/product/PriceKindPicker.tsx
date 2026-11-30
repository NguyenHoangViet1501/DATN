"use client";

import { Select, type SelectOption } from "@/components/ui/Select";
import type { PriceSource } from "@/features/product/api/price-import-api";

/**
 * Loại giá import. SUPPLIER = bảng giá TRẢ SUP (giá vốn xưởng) — đi endpoint riêng
 * /api/v1/supplier-prices, lưu ở bộ bảng supplier_* chứ không phải bảng giá bán.
 */
export type ImportKind = PriceSource | "SUPPLIER";

const OPTIONS: readonly SelectOption<ImportKind>[] = [
  { value: "FACTORY", label: "Giá xưởng", hint: "Giá bán theo xưởng" },
  { value: "PROMOTION", label: "Giá khuyến mãi", hint: "File CTKM, tự đọc thời hạn trong file" },
  { value: "SUPPLIER", label: "Giá trả sup", hint: "Giá vốn trả xưởng" },
];

/** Dropdown chọn loại bảng giá. */
export function PriceKindPicker({
  value,
  onChange,
}: {
  value: ImportKind;
  onChange: (kind: ImportKind) => void;
}) {
  return (
    <div className="flex flex-col gap-1 text-sm">
      <span className="font-medium text-zinc-700">Loại giá</span>
      <Select value={value} onChange={onChange} options={OPTIONS} ariaLabel="Loại giá" />
    </div>
  );
}
