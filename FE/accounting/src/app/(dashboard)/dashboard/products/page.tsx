"use client";

import { type ReactNode, useEffect, useMemo, useState } from "react";
import { AutoProductUpdateDialog } from "@/components/product/AutoProductUpdateDialog";
import { ImportPriceSheetDialog } from "@/components/product/ImportPriceSheetDialog";
import { ImportProductUpdateDialog } from "@/components/product/ImportProductUpdateDialog";
import { ImportTier6Dialog } from "@/components/product/ImportTier6Dialog";
import { ProductCatalogTable } from "@/components/product/ProductCatalogTable";
import { ProductTabs } from "@/components/product/ProductTabs";
import {
  useProductCatalog,
  useProductVariants,
  type VariantRowKey,
} from "@/features/product/hooks/use-products";
import { useLocations } from "@/features/location/hooks/use-locations";

const PAGE_SIZE = 20;

export default function ProductsPage() {
  const [page, setPage] = useState(0);
  const [expanded, setExpanded] = useState<VariantRowKey | null>(null);
  const [search, setSearch] = useState("");
  const [appliedQ, setAppliedQ] = useState("");
  const [tag, setTag] = useState("");
  // Xem bảng giá XƯỞNG hiệu lực vào 1 ngày cụ thể (rỗng = hôm nay). Giá xưởng có nhiều cửa sổ thời
  // gian nên chỉ xem theo 1 ngày, không xem theo khoảng.
  const [date, setDate] = useState("");
  const [importOpen, setImportOpen] = useState(false);
  const [tier6Open, setTier6Open] = useState(false);
  const [updateOpen, setUpdateOpen] = useState(false);
  const [autoUpdateOpen, setAutoUpdateOpen] = useState(false);

  // Debounce ô tìm kiếm 300ms → đổi appliedQ + về trang đầu.
  useEffect(() => {
    const timer = setTimeout(() => {
      setAppliedQ(search.trim());
      setPage(0);
      setExpanded(null);
    }, 300);
    return () => clearTimeout(timer);
  }, [search]);

  const catalog = useProductCatalog(page, PAGE_SIZE, appliedQ, tag, "FACTORY", date);
  const variantsQuery = useProductVariants(expanded);

  // Danh sách tag lấy từ bảng locations (distinct), sắp alpha.
  const locations = useLocations();
  const tags = useMemo(() => {
    const set = new Set((locations.data ?? []).map((l) => l.tag));
    return [...set].sort();
  }, [locations.data]);

  const data = catalog.data;
  const totalPages = data?.totalPages ?? 0;
  const filtering = appliedQ !== "" || tag !== "";
  const expandedKey = expanded
    ? `${expanded.shortcode}|${expanded.size}|${expanded.locationId}`
    : null;

  const onToggleRow = (shortcode: string, size: string, locationId: string) => {
    setExpanded((cur) =>
      cur && cur.shortcode === shortcode && cur.size === size && cur.locationId === locationId
        ? null
        : { shortcode, size, locationId },
    );
  };

  const goPage = (next: number) => {
    setExpanded(null);
    setPage(next);
  };

  const onTagChange = (value: string) => {
    setTag(value);
    setPage(0);
    setExpanded(null);
  };

  return (
    <div className="flex flex-col gap-4">
      <div className="flex items-start justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold text-brand-navy">Danh sách sản phẩm</h1>
          <p className="mt-1 text-sm text-zinc-500">
            Giá &amp; shipping theo bảng giá đã import. Bấm 1 sản phẩm để xem SKU chi tiết.
          </p>
        </div>
        <div className="flex shrink-0 gap-2">
          <button
            type="button"
            onClick={() => setTier6Open(true)}
            className="rounded-md border border-brand px-3 py-2 text-sm font-medium text-brand hover:bg-brand/10"
          >
            + Import giá Tier 6
          </button>
          <button
            type="button"
            onClick={() => setImportOpen(true)}
            className="rounded-md bg-brand px-3 py-2 text-sm font-medium text-white hover:bg-brand/90"
          >
            + Import bảng giá
          </button>
          <button
            type="button"
            onClick={() => setUpdateOpen(true)}
            className="rounded-md border border-brand px-3 py-2 text-sm font-medium text-brand hover:bg-brand/10"
          >
            + Update sản phẩm
          </button>
          <button
            type="button"
            onClick={() => setAutoUpdateOpen(true)}
            className="rounded-md bg-brand-navy px-3 py-2 text-sm font-medium text-white hover:bg-brand-navy/90"
          >
            ⚡ Tự động cập nhật
          </button>
        </div>
      </div>

      <ProductTabs />

      <ImportPriceSheetDialog open={importOpen} onClose={() => setImportOpen(false)} />
      <ImportTier6Dialog open={tier6Open} onClose={() => setTier6Open(false)} />
      <ImportProductUpdateDialog open={updateOpen} onClose={() => setUpdateOpen(false)} />
      <AutoProductUpdateDialog open={autoUpdateOpen} onClose={() => setAutoUpdateOpen(false)} />

      <div className="flex flex-wrap items-center gap-3">
        <input
          type="search"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          placeholder="Tìm theo tên, shortcode hoặc SKU..."
          aria-label="Tìm theo tên sản phẩm, shortcode hoặc SKU"
          className="w-full max-w-sm rounded-md border border-zinc-300 px-3 py-2 text-sm focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
        />
        <select
          value={tag}
          onChange={(e) => onTagChange(e.target.value)}
          aria-label="Lọc theo tag (location)"
          className="rounded-md border border-zinc-300 px-3 py-2 text-sm focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
        >
          <option value="">Tất cả tag</option>
          {tags.map((t) => (
            <option key={t} value={t}>
              {t}
            </option>
          ))}
        </select>
        <label className="flex items-center gap-2 text-sm text-zinc-600">
          <span className="whitespace-nowrap">Xem giá ngày</span>
          <input
            type="date"
            value={date}
            onChange={(e) => {
              setDate(e.target.value);
              setPage(0);
              setExpanded(null);
            }}
            aria-label="Xem bảng giá xưởng hiệu lực vào ngày"
            className="rounded-md border border-zinc-300 px-3 py-2 text-sm focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
          />
          {date ? (
            <button
              type="button"
              onClick={() => {
                setDate("");
                setPage(0);
                setExpanded(null);
              }}
              className="rounded-md border border-zinc-300 px-2 py-1 text-xs font-medium text-zinc-600 hover:bg-zinc-100"
            >
              Hôm nay
            </button>
          ) : null}
        </label>
      </div>

      {catalog.isLoading ? (
        <p className="text-sm text-zinc-500">Đang tải sản phẩm...</p>
      ) : catalog.isError ? (
        <div className="flex flex-col items-start gap-2 rounded-md bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được danh sách sản phẩm.</span>
          <button
            type="button"
            onClick={() => void catalog.refetch()}
            className="rounded-md border border-zinc-300 px-3 py-1.5 font-medium text-zinc-700 hover:bg-zinc-100"
          >
            Thử lại
          </button>
        </div>
      ) : !data || data.items.length === 0 ? (
        <p className="text-sm text-zinc-500">
          {filtering ? "Không tìm thấy sản phẩm khớp bộ lọc." : "Chưa có sản phẩm nào."}
        </p>
      ) : (
        <>
          <ProductCatalogTable
            groups={data.items}
            columns={data.columns}
            expandedKey={expandedKey}
            onToggle={onToggleRow}
            variants={variantsQuery.data}
            variantsLoading={variantsQuery.isLoading}
          />

          <div className="flex items-center justify-between text-sm text-zinc-600">
            <span>
              Trang {page + 1} / {Math.max(totalPages, 1)} · {data.totalElements} sản phẩm
            </span>
            <div className="flex gap-2">
              <PageButton onClick={() => goPage(page - 1)} disabled={page <= 0}>
                ← Trước
              </PageButton>
              <PageButton onClick={() => goPage(page + 1)} disabled={page + 1 >= totalPages}>
                Sau →
              </PageButton>
            </div>
          </div>
        </>
      )}
    </div>
  );
}

function PageButton({
  children,
  onClick,
  disabled,
}: {
  children: ReactNode;
  onClick: () => void;
  disabled: boolean;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      disabled={disabled}
      className="rounded-md border border-zinc-300 px-3 py-1.5 font-medium text-zinc-700 transition-colors hover:bg-zinc-100 disabled:cursor-not-allowed disabled:opacity-50"
    >
      {children}
    </button>
  );
}
