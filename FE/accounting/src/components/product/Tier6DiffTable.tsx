"use client";

import { useMemo, useState } from "react";
import { Pagination } from "@/components/ui/Pagination";
import type { Tier6DiffAction, Tier6DiffRow } from "@/features/product/schemas/tier6-oracle-schema";

const PAGE_SIZE = 50;

const TABS: ReadonlyArray<{ action: Tier6DiffAction; label: string }> = [
  { action: "CHANGED", label: "Đổi giá" },
  { action: "ADDED", label: "Thêm mới" },
  { action: "SKU_NOT_FOUND", label: "SKU không khớp" },
];

interface Props {
  rows: readonly Tier6DiffRow[];
  counts: Record<Tier6DiffAction, number>;
}

/**
 * Bảng chi tiết chênh lệch giá tier 6: tab theo nhóm + tìm theo SKU/shortcode + phân trang 50 dòng.
 * Dữ liệu đã nằm sẵn ở client (BE chỉ trả nhóm đáng xem, không trả hơn 20k dòng giữ nguyên) nên lọc
 * và phân trang ngay tại đây, không gọi lại API mỗi lần đổi trang.
 */
export function Tier6DiffTable({ rows, counts }: Props) {
  const [action, setAction] = useState<Tier6DiffAction>("CHANGED");
  const [search, setSearch] = useState("");
  const [page, setPage] = useState(0);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return rows.filter(
      (r) =>
        r.action === action &&
        (q === "" ||
          r.sku.toLowerCase().includes(q) ||
          (r.shortcode ?? "").toLowerCase().includes(q) ||
          (r.productName ?? "").toLowerCase().includes(q)),
    );
  }, [rows, action, search]);

  const totalPages = Math.ceil(filtered.length / PAGE_SIZE);
  const safePage = Math.min(page, Math.max(totalPages - 1, 0));
  const pageRows = filtered.slice(safePage * PAGE_SIZE, safePage * PAGE_SIZE + PAGE_SIZE);

  const selectTab = (next: Tier6DiffAction) => {
    setAction(next);
    setPage(0);
  };

  return (
    <div className="flex min-h-0 flex-col gap-2">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex flex-wrap gap-1" role="tablist" aria-label="Nhóm chênh lệch">
          {TABS.map((tab) => (
            <button
              key={tab.action}
              type="button"
              role="tab"
              aria-selected={action === tab.action}
              onClick={() => selectTab(tab.action)}
              className={`rounded-md px-3 py-1.5 text-sm font-medium ${
                action === tab.action
                  ? "bg-brand/10 text-brand"
                  : "text-zinc-600 hover:bg-zinc-100"
              }`}
            >
              {tab.label} ({counts[tab.action]})
            </button>
          ))}
        </div>
        <input
          type="search"
          value={search}
          onChange={(e) => {
            setSearch(e.target.value);
            setPage(0);
          }}
          placeholder="Tìm SKU / shortcode / tên..."
          aria-label="Tìm trong danh sách chênh lệch"
          className="w-56 rounded-md border border-zinc-300 px-3 py-1.5 text-sm focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
        />
      </div>

      {pageRows.length === 0 ? (
        <p className="rounded-md bg-zinc-50 p-3 text-sm text-zinc-500">
          Không có dòng nào trong nhóm này.
        </p>
      ) : (
        <div className="max-h-80 overflow-auto rounded-md border border-zinc-200">
          <table className="w-full text-left text-xs">
            <thead className="sticky top-0 bg-zinc-50 text-zinc-500">
              <tr className="whitespace-nowrap">
                <th className="px-2 py-1.5">SKU</th>
                <th className="px-2 py-1.5">Sản phẩm</th>
                <th className="px-2 py-1.5">Size</th>
                <th className="px-2 py-1.5">Màu</th>
                <th className="px-2 py-1.5">Xưởng</th>
                <th className="px-2 py-1.5 text-right">Giá cũ</th>
                <th className="px-2 py-1.5 text-right">Giá mới</th>
              </tr>
            </thead>
            <tbody>
              {pageRows.map((row) => (
                <tr
                  key={`${row.sku}|${row.variantId ?? "none"}`}
                  className="border-t border-zinc-100"
                >
                  <td className="px-2 py-1.5 font-medium text-brand-navy">{row.sku}</td>
                  <td className="px-2 py-1.5">{row.productName ?? "—"}</td>
                  <td className="px-2 py-1.5">{row.sizeName ?? "—"}</td>
                  <td className="px-2 py-1.5">{row.colorName ?? "—"}</td>
                  <td className="px-2 py-1.5">{row.locationTag ?? "—"}</td>
                  <td className="px-2 py-1.5 text-right text-zinc-500">
                    {row.oldPrice === null ? "—" : row.oldPrice.toFixed(2)}
                  </td>
                  <td className="px-2 py-1.5 text-right">
                    <PriceDelta oldPrice={row.oldPrice} newPrice={row.newPrice} />
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {totalPages > 1 ? (
        <Pagination
          page={safePage}
          totalPages={totalPages}
          totalElements={filtered.length}
          onPageChange={setPage}
          itemLabel="dòng"
        />
      ) : null}
    </div>
  );
}

/** Giá mới kèm dấu tăng/giảm — màu chỉ là bổ trợ, mũi tên mới là tín hiệu chính (§2.12). */
function PriceDelta({ oldPrice, newPrice }: { oldPrice: number | null; newPrice: number }) {
  if (oldPrice === null) {
    return <span className="font-medium text-brand-navy">{newPrice.toFixed(2)}</span>;
  }
  const up = newPrice > oldPrice;
  return (
    <span className={`font-medium ${up ? "text-red-600" : "text-green-700"}`}>
      {newPrice.toFixed(2)} {up ? "▲" : "▼"}
      <span className="sr-only">{up ? "tăng" : "giảm"}</span>
    </span>
  );
}
