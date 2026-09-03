import type { ReactNode } from "react";
import { ChevronDown, ChevronRight, MapPin } from "lucide-react";
import { Badge } from "@/components/ui/Badge";
import { ID_COLS, ID_LEFT } from "./ProductCatalogHeader";

/**
 * Phần dòng mà bảng cần để vẽ (6 cột định danh + cửa sổ hiệu lực). Khai báo tối thiểu để bảng giá
 * bán và bảng giá trả sup dùng CHUNG một dòng — 2 bảng khác nhau về bộ cột giá, không khác về
 * khung hiển thị.
 */
export interface CatalogRowLike {
  size: string | null | undefined;
  color: string | null | undefined;
  location: string | null | undefined;
  locationId: string | null;
  sku: string | null | undefined;
  applyFrom: string | null;
  applyTo: string | null;
}

export interface CatalogGroupLike {
  shortcode: string;
  productName: string;
  category: string | null | undefined;
}

/** 1 cột giá: nhãn để vẽ header + cách lấy giá trị của dòng kiểu {@code R}. */
export interface CatalogColumnLike<R> {
  key: string;
  group: string;
  label: string;
  get: (row: R) => string;
}

interface ProductCatalogSummaryRowProps<R extends CatalogRowLike> {
  group: CatalogGroupLike;
  row: R;
  priceCols: ReadonlyArray<CatalogColumnLike<R>>;
  groupStart: boolean[];
  isOpen: boolean;
  totalCols: number;
  showApplyWindow: boolean;
  variants: R[] | undefined;
  variantsLoading: boolean;
  onToggle: () => void;
}

export function ProductCatalogSummaryRow<R extends CatalogRowLike>({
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
}: ProductCatalogSummaryRowProps<R>) {
  const expandable = row.locationId != null;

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
        {idCells(
          {
            category: group.category ? (
              <Badge variant="neutral" className="text-2xs">
                {group.category}
              </Badge>
            ) : (
              "—"
            ),
            product: (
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
            ),
            size: row.size ? <span className="font-medium">{row.size}</span> : "—",
            color: row.color ? <span className="text-zinc-700">{row.color}</span> : "—",
            shortcode: group.shortcode ? (
              <span className="rounded bg-zinc-100 px-1.5 py-0.5 font-mono text-xs font-semibold text-zinc-800 border border-zinc-200">
                {group.shortcode}
              </span>
            ) : (
              "—"
            ),
            location: row.location ? (
              <span className="flex items-center gap-1 text-xs text-zinc-700">
                <MapPin className="h-3 w-3 text-zinc-400 shrink-0" />
                <span className="break-words whitespace-normal">{row.location}</span>
              </span>
            ) : (
              "—"
            ),
          },
          isOpen ? "bg-orange-50" : "bg-white",
        )}
        {priceCols.map((c, i) => (
          <td
            key={c.key}
            style={{ minWidth: 84, width: 84 }}
            className={
              "border-r border-b border-zinc-200 px-2 py-1.5 text-right font-mono text-xs text-zinc-800 whitespace-nowrap " +
              (isOpen ? "bg-orange-50" : "bg-white") +
              (groupStart[i] ? " border-l-2 border-l-slate-300" : "")
            }
          >
            {c.get(row)}
          </td>
        ))}
        {showApplyWindow ? (
          <td className="border-r border-b border-l-2 border-l-slate-300 border-zinc-200 bg-white px-2 py-1.5 text-center whitespace-nowrap text-xs text-zinc-600">
            {fmtWindow(row)}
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
              {idCells(
                {
                  category: "",
                  product: (
                    <div className="pl-4">
                      <span className="inline-block break-all rounded-md border border-amber-300 bg-amber-100 px-2 py-0.5 font-mono text-[11px] font-semibold text-amber-900 shadow-2xs">
                        SKU: {v.sku}
                      </span>
                    </div>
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
                  style={{ minWidth: 84, width: 84 }}
                  className={
                    "border-r border-b border-zinc-200 bg-amber-50 px-2 py-1.5 text-right font-mono text-xs text-amber-950 whitespace-nowrap " +
                    (groupStart[i2] ? "border-l-2 border-l-slate-300" : "")
                  }
                >
                  {c.get(v)}
                </td>
              ))}
              {showApplyWindow ? (
                <td className="border-r border-b border-l-2 border-l-slate-300 border-zinc-200 bg-amber-50 px-2 py-1.5 text-center whitespace-nowrap text-xs text-zinc-600">
                  {fmtWindow(v)}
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
  return order.map((key, i) => {
    const isLastIdCol = i === ID_COLS.length - 1;
    const w = ID_COLS[i]?.width ?? 100;
    return (
      <td
        key={key}
        style={{
          position: "sticky",
          left: ID_LEFT[i],
          zIndex: 20,
          minWidth: w,
          width: w,
          maxWidth: w,
          boxSizing: "border-box",
        }}
        className={
          `border-b border-zinc-200 px-2.5 py-2 align-middle text-xs ${bgClass} ` +
          (isLastIdCol ? "border-r-2 border-r-slate-300" : "border-r border-zinc-200")
        }
      >
        <div className="w-full break-words whitespace-normal leading-snug">{values[key]}</div>
      </td>
    );
  });
}

function fmtWindow(row: CatalogRowLike): string {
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

function fmtDate(iso: string): string {
  const [y, m, d] = iso.split("-");
  return y && m && d ? `${d}/${m}/${y.slice(2)}` : iso;
}
