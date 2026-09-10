"use client";

import type { ImportTaxProductGroup, ImportTaxRow } from "@/features/tax/schemas/tax-schema";
import { ImportTaxCatalogHeader } from "./ImportTaxCatalogHeader";
import { ImportTaxCatalogSummaryRow } from "./ImportTaxCatalogSummaryRow";

export function rowKey(shortcode: string, size: string, locationId: string): string {
  return `${shortcode}|${size}|${locationId}`;
}

interface Props {
  groups: ImportTaxProductGroup[];
  expandedKey: string | null;
  onToggle: (shortcode: string, size: string, locationId: string) => void;
  variants: ImportTaxRow[] | undefined;
  variantsLoading: boolean;
  onDelete: (id: number) => void;
  deletingId: number | null;
  calcType: "quantity" | "package";
  /** Có cột "Hành động" (nút Xoá) hay không — chỉ quản trị viên. */
  canDelete: boolean;
}

/** Component Bảng Thuế nhập khẩu fill 100% chiều rộng khung hình, không cuộn ngang. */
export function ImportTaxCatalogTable({
  groups,
  expandedKey,
  onToggle,
  variants,
  variantsLoading,
  onDelete,
  deletingId,
  calcType,
  canDelete,
}: Props) {
  // Bỏ cột "Hành động" khi không phải admin → colSpan của các dòng thông báo phải giảm theo,
  // nếu không bảng sẽ bị lệch một ô.
  const totalCols = canDelete ? 9 : 8;

  return (
    <div className="max-h-[72vh] overflow-y-auto rounded-xl border border-zinc-200/80 bg-white shadow-xs">
      <table className="w-full border-separate border-spacing-0 text-xs">
        <colgroup>
          <col style={{ width: "11%" }} />
          <col style={{ width: "27%" }} />
          <col style={{ width: "8%" }} />
          <col style={{ width: "10%" }} />
          <col style={{ width: "12%" }} />
          <col style={{ width: "12%" }} />
          <col style={{ width: "10%" }} />
          <col style={{ width: "10%" }} />
          {canDelete ? <col style={{ width: "8%" }} /> : null}
        </colgroup>
        <ImportTaxCatalogHeader calcType={calcType} canDelete={canDelete} />
        <tbody className="divide-y divide-zinc-100">
          {groups.flatMap((group) => {
            const rows = group.rows.length > 0 ? group.rows : [emptyRow()];
            return rows.map((row, idx) => {
              const size = row.size ?? "";
              const locationId = row.locationId ?? "";
              const key = rowKey(group.shortcode, size, locationId);
              const isOpen = expandedKey === key && locationId !== "";

              return (
                <ImportTaxCatalogSummaryRow
                  key={`${group.shortcode}-${idx}`}
                  group={group}
                  row={row}
                  isOpen={isOpen}
                  totalCols={totalCols}
                  variants={isOpen ? variants : undefined}
                  variantsLoading={isOpen && variantsLoading}
                  onToggle={() => onToggle(group.shortcode, size, locationId)}
                  onDelete={onDelete}
                  deletingId={deletingId}
                  calcType={calcType}
                  canDelete={canDelete}
                />
              );
            });
          })}
        </tbody>
      </table>
    </div>
  );
}

function emptyRow(): ImportTaxRow {
  return {
    size: null,
    color: null,
    locationName: null,
    locationId: null,
    sku: null,
    taxUs: null,
    taxEu: null,
    taxWw: null,
    id: null,
  };
}
