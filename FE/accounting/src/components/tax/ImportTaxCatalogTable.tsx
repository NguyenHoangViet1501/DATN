"use client";

import * as React from "react";
import type { ReactNode } from "react";
import type { ImportTaxProductGroup, ImportTaxRow } from "@/features/tax/schemas/tax-schema";

/** Khoá 1 dòng summary = (shortcode, size, location). */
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
}

export function ImportTaxCatalogTable({
  groups,
  expandedKey,
  onToggle,
  variants,
  variantsLoading,
  onDelete,
  deletingId,
  calcType,
}: Props) {
  const totalCols = 9;

  return (
    <div className="max-h-[70vh] overflow-auto rounded-md border border-zinc-200">
      <table className="w-full border-separate border-spacing-0 text-xs">
        <thead>
          <tr>
            <th className="sticky top-0 z-20 border-r border-b border-zinc-400 bg-zinc-100 px-2 py-2 text-left font-semibold" style={{ width: 130 }}>
              Category
            </th>
            <th className="sticky top-0 z-20 border-r border-b border-zinc-400 bg-zinc-100 px-2 py-2 text-left font-semibold" style={{ minWidth: 230 }}>
              Product
            </th>
            <th className="sticky top-0 z-20 border-r border-b border-zinc-400 bg-zinc-100 px-2 py-2 text-left font-semibold" style={{ width: 70 }}>
              Size
            </th>
            <th className="sticky top-0 z-20 border-r border-b border-zinc-400 bg-zinc-100 px-2 py-2 text-left font-semibold" style={{ width: 110 }}>
              Color
            </th>
            <th className="sticky top-0 z-20 border-r border-b border-zinc-400 bg-zinc-100 px-2 py-2 text-left font-semibold" style={{ width: 140 }}>
              Short code
            </th>
            <th className="sticky top-0 z-20 border-r border-b border-zinc-400 bg-zinc-100 px-2 py-2 text-left font-semibold" style={{ width: 150 }}>
              Location
            </th>
            <th className="sticky top-0 z-20 border-r border-b border-zinc-400 bg-zinc-100 px-2 py-2 text-right font-semibold" style={{ width: 90 }}>
              {calcType === "quantity" ? "Tax US" : "Tax EU"}
            </th>
            <th className="sticky top-0 z-20 border-r border-b border-zinc-400 bg-zinc-100 px-2 py-2 text-right font-semibold" style={{ width: 90 }}>
              Tax WW
            </th>
            <th className="sticky top-0 z-20 border-b border-zinc-400 bg-zinc-100 px-2 py-2 text-center font-semibold" style={{ width: 100 }}>
              Hành động
            </th>
          </tr>
        </thead>
        <tbody>
          {groups.flatMap((group) => {
            const rows = group.rows.length > 0 ? group.rows : [emptyRow()];
            return rows.map((row, idx) => {
              const size = row.size ?? "";
              const locationId = row.locationId ?? "";
              const key = rowKey(group.shortcode, size, locationId);
              const isOpen = expandedKey === key && locationId !== "";

              return (
                <SummaryRow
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
  isOpen,
  totalCols,
  variants,
  variantsLoading,
  onToggle,
  onDelete,
  deletingId,
  calcType,
}: {
  group: ImportTaxProductGroup;
  row: ImportTaxRow;
  isOpen: boolean;
  totalCols: number;
  variants: ImportTaxRow[] | undefined;
  variantsLoading: boolean;
  onToggle: () => void;
  onDelete: (id: number) => void;
  deletingId: number | null;
  calcType: "quantity" | "package";
}) {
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
        className={expandable ? "cursor-pointer" : ""}
      >
        {mainCells(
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
            color: row.color ?? "All color",
            shortcode: group.shortcode,
            location: row.locationName ?? "",
            taxFirst: getTaxFirst(row),
            taxSecond: row.taxWw != null ? `$${row.taxWw.toFixed(2)}` : "—",
          },
          "bg-white",
        )}
        <td className="border-b border-zinc-200 bg-white px-2 py-1 text-center whitespace-nowrap">
          {row.id != null ? (
            <DeleteBtn
              id={row.id}
              onClick={handleDeleteClick}
              disabled={deletingId === row.id}
            />
          ) : (
            "—"
          )}
        </td>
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
              {mainCells(
                {
                  category: "",
                  product: (
                    <span className="pl-4 font-mono text-[11px] text-zinc-500">{v.sku}</span>
                  ),
                  size: v.size ?? "",
                  color: v.color ?? "",
                  shortcode: "",
                  location: v.locationName ?? "",
                  taxFirst: getTaxFirst(v),
                  taxSecond: v.taxWw != null ? `$${v.taxWw.toFixed(2)}` : "—",
                },
                "bg-amber-50",
              )}
              <td className="border-b border-zinc-200 bg-amber-50 px-2 py-1 text-center whitespace-nowrap">
                {v.id != null ? (
                  <DeleteBtn
                    id={v.id}
                    onClick={handleDeleteClick}
                    disabled={deletingId === v.id}
                  />
                ) : (
                  "—"
                )}
              </td>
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

/** Render 8 ô nội dung chính. */
function mainCells(
  values: {
    category: ReactNode;
    product: ReactNode;
    size: ReactNode;
    color: ReactNode;
    shortcode: ReactNode;
    location: ReactNode;
    taxFirst: ReactNode;
    taxSecond: ReactNode;
  },
  bgClass: string,
) {
  return (
    <>
      <td className={`border-r border-b border-zinc-200 px-2 py-1 align-top ${bgClass}`}>
        {values.category}
      </td>
      <td className={`border-r border-b border-zinc-200 px-2 py-1 align-top ${bgClass}`}>
        {values.product}
      </td>
      <td className={`border-r border-b border-zinc-200 px-2 py-1 align-top ${bgClass}`}>
        {values.size}
      </td>
      <td className={`border-r border-b border-zinc-200 px-2 py-1 align-top ${bgClass}`}>
        {values.color}
      </td>
      <td className={`border-r border-b border-zinc-200 px-2 py-1 align-top ${bgClass}`}>
        {values.shortcode}
      </td>
      <td className={`border-r border-b border-zinc-200 px-2 py-1 align-top ${bgClass}`}>
        {values.location}
      </td>
      <td className={`border-r border-b border-zinc-200 px-2 py-1 text-right whitespace-nowrap ${bgClass}`}>
        {values.taxFirst}
      </td>
      <td className={`border-r border-b border-zinc-200 px-2 py-1 text-right whitespace-nowrap ${bgClass}`}>
        {values.taxSecond}
      </td>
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
      className="rounded border border-red-200 px-2.5 py-1 text-[11px] font-medium text-red-600 hover:bg-red-50 transition-colors disabled:opacity-50"
    >
      Xoá
    </button>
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
