import { ChevronDown, ChevronRight, MapPin, Trash2 } from "lucide-react";
import { Badge } from "@/components/ui/Badge";
import type { ImportTaxProductGroup, ImportTaxRow } from "@/features/tax/schemas/tax-schema";

interface ImportTaxCatalogSummaryRowProps {
  group: ImportTaxProductGroup;
  row: ImportTaxRow;
  isOpen: boolean;
  totalCols: number;
  variants: ImportTaxRow[] | undefined;
  variantsLoading: boolean;
  onToggle: () => void;
  onDelete: (id: number) => void;
  deletingId: number | null;
  canDelete: boolean;
  calcType: "quantity" | "package";
}

export function ImportTaxCatalogSummaryRow({
  group,
  row,
  isOpen,
  totalCols,
  variants,
  variantsLoading,
  onToggle,
  onDelete,
  deletingId,
  calcType,
  canDelete,
}: ImportTaxCatalogSummaryRowProps) {
  const expandable = row.locationId != null && row.locationId !== "";

  const handleDeleteClick = (e: React.MouseEvent, id: number) => {
    e.stopPropagation();
    onDelete(id);
  };

  const getTaxFirst = (r: ImportTaxRow) => {
    if (calcType === "quantity") {
      return r.taxUs != null ? `$${r.taxUs.toFixed(2)}` : "—";
    } else {
      return r.taxEu != null ? `$${r.taxEu.toFixed(2)}` : "—";
    }
  };

  return (
    <>
      <tr
        onClick={expandable ? onToggle : undefined}
        className={
          "transition-colors " +
          (expandable ? "cursor-pointer hover:bg-orange-50/80" : "") +
          (isOpen ? " bg-orange-50" : "")
        }
      >
        <td className="border-b border-r border-zinc-200 px-3 py-2 align-middle text-xs">
          {group.category ? (
            <Badge variant="neutral" className="text-2xs">
              {group.category}
            </Badge>
          ) : (
            "—"
          )}
        </td>
        <td className="border-b border-r border-zinc-200 px-3 py-2 align-middle text-xs">
          <div className="flex items-start gap-1.5 font-semibold text-brand-navy">
            {expandable ? (
              <span className="shrink-0 text-brand transition-transform duration-200 mt-0.5">
                {isOpen ? (
                  <ChevronDown className="h-4 w-4 text-brand" />
                ) : (
                  <ChevronRight className="h-4 w-4 text-zinc-400 group-hover:text-brand" />
                )}
              </span>
            ) : null}
            <span className="break-words whitespace-normal leading-snug">{group.productName}</span>
          </div>
        </td>
        <td className="border-b border-r border-zinc-200 px-3 py-2 align-middle text-xs font-medium text-zinc-800">
          {row.size ?? "—"}
        </td>
        <td className="border-b border-r border-zinc-200 px-3 py-2 align-middle text-xs text-zinc-700">
          {row.color ?? "All color"}
        </td>
        <td className="border-b border-r border-zinc-200 px-3 py-2 align-middle text-xs">
          {group.shortcode ? (
            <span className="rounded bg-zinc-100 px-1.5 py-0.5 font-mono text-xs font-semibold text-zinc-800 border border-zinc-200">
              {group.shortcode}
            </span>
          ) : (
            "—"
          )}
        </td>
        <td className="border-b border-r-2 border-r-slate-300 border-zinc-200 px-3 py-2 align-middle text-xs text-zinc-700">
          {row.locationName ? (
            <span className="flex items-center gap-1">
              <MapPin className="h-3 w-3 text-zinc-400 shrink-0" />
              <span className="break-words whitespace-normal">{row.locationName}</span>
            </span>
          ) : (
            "—"
          )}
        </td>
        <td className="border-b border-r border-zinc-200 px-3 py-2 text-right font-mono text-xs font-semibold text-zinc-900 whitespace-nowrap">
          {getTaxFirst(row)}
        </td>
        <td className="border-b border-r border-zinc-200 px-3 py-2 text-right font-mono text-xs font-semibold text-zinc-900 whitespace-nowrap">
          {row.taxWw != null ? `$${row.taxWw.toFixed(2)}` : "—"}
        </td>
        {canDelete ? (
          <td className="border-b border-zinc-200 px-2 py-2 text-center whitespace-nowrap">
            {row.id != null ? (
              <DeleteBtn id={row.id} onClick={handleDeleteClick} disabled={deletingId === row.id} />
            ) : (
              "—"
            )}
          </td>
        ) : null}
      </tr>

      {isOpen && variantsLoading ? (
        <tr>
          <td colSpan={totalCols} className="bg-amber-50 px-4 py-3 text-xs text-amber-800 italic">
            Đang tải dữ liệu SKU chi tiết...
          </td>
        </tr>
      ) : null}

      {isOpen && !variantsLoading
        ? (variants ?? []).map((v, i) => (
            <tr
              key={`sku-${i}`}
              className="border-l-4 border-l-brand bg-amber-50 hover:bg-amber-100/80 transition-colors"
            >
              <td className="border-b border-r border-zinc-200 bg-amber-50 px-3 py-2 text-xs"></td>
              <td className="border-b border-r border-zinc-200 bg-amber-50 px-3 py-2 text-xs">
                <div className="pl-4">
                  <span className="inline-block break-all rounded-md border border-amber-300 bg-amber-100 px-2 py-0.5 font-mono text-[11px] font-semibold text-amber-900 shadow-2xs">
                    SKU: {v.sku}
                  </span>
                </div>
              </td>
              <td className="border-b border-r border-zinc-200 bg-amber-50 px-3 py-2 text-xs font-medium text-amber-950">
                {v.size ?? "—"}
              </td>
              <td className="border-b border-r border-zinc-200 bg-amber-50 px-3 py-2 text-xs text-amber-950">
                {v.color ?? "—"}
              </td>
              <td className="border-b border-r border-zinc-200 bg-amber-50 px-3 py-2 text-xs"></td>
              <td className="border-b border-r-2 border-r-slate-300 border-zinc-200 bg-amber-50 px-3 py-2 text-xs text-amber-950">
                {v.locationName ?? "—"}
              </td>
              <td className="border-b border-r border-zinc-200 bg-amber-50 px-3 py-2 text-right font-mono text-xs text-amber-950 whitespace-nowrap">
                {getTaxFirst(v)}
              </td>
              <td className="border-b border-r border-zinc-200 bg-amber-50 px-3 py-2 text-right font-mono text-xs text-amber-950 whitespace-nowrap">
                {v.taxWw != null ? `$${v.taxWw.toFixed(2)}` : "—"}
              </td>
              {canDelete ? (
                <td className="border-b border-zinc-200 bg-amber-50 px-2 py-2 text-center whitespace-nowrap">
                  {v.id != null ? (
                    <DeleteBtn id={v.id} onClick={handleDeleteClick} disabled={deletingId === v.id} />
                  ) : (
                    "—"
                  )}
                </td>
              ) : null}
            </tr>
          ))
        : null}

      {isOpen && !variantsLoading && (variants ?? []).length === 0 ? (
        <tr>
          <td colSpan={totalCols} className="bg-amber-50 px-4 py-3 text-xs text-amber-800 italic">
            Không tìm thấy SKU chi tiết cho sản phẩm này.
          </td>
        </tr>
      ) : null}
    </>
  );
}

function DeleteBtn({
  id,
  onClick,
  disabled,
}: {
  id: number;
  onClick: (e: React.MouseEvent, id: number) => void;
  disabled: boolean;
}) {
  return (
    <button
      id={`btn-delete-import-tax-${id}`}
      type="button"
      onClick={(e) => onClick(e, id)}
      disabled={disabled}
      title="Xoá cấu hình thuế"
      className="inline-flex items-center gap-1 rounded-md border border-red-200 bg-red-50/50 px-2 py-1 text-2xs font-semibold text-red-600 hover:bg-red-100 hover:text-red-700 transition-colors disabled:opacity-50"
    >
      <Trash2 className="h-3 w-3" />
      Xoá
    </button>
  );
}
