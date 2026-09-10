"use client";

import { useEffect, useMemo, useState } from "react";
import { useIsAdmin } from "@/stores/auth-store";
import { ImportMergedDialog } from "@/components/product/ImportMergedDialog";
import { ProductCatalogTable } from "@/components/product/ProductCatalogTable";
import { ProductTabs } from "@/components/product/ProductTabs";
import { Pagination } from "@/components/ui/Pagination";
import {
  useProductCatalog,
  useProductVariants,
  type VariantRowKey,
} from "@/features/product/hooks/use-products";
import { useLocations } from "@/features/location/hooks/use-locations";

const PAGE_SIZE = 20;

/** Tab "Giá merge": bảng y hệt danh sách sản phẩm nhưng chỉ SP có giá đầy đủ đã gộp (source=MERGED). */
export default function MergedProductsPage() {
  const [page, setPage] = useState(0);
  // Import / cập nhật giá chỉ dành cho quản trị viên — BE chặn bằng @PreAuthorize.
  // Xem danh mục, lọc, tìm kiếm thì cả hai vai trò dùng chung.
  const isAdmin = useIsAdmin();
  const [expanded, setExpanded] = useState<VariantRowKey | null>(null);
  const [search, setSearch] = useState("");
  const [appliedQ, setAppliedQ] = useState("");
  const [tag, setTag] = useState("");
  const [importOpen, setImportOpen] = useState(false);

  useEffect(() => {
    const timer = setTimeout(() => {
      setAppliedQ(search.trim());
      setPage(0);
      setExpanded(null);
    }, 300);
    return () => clearTimeout(timer);
  }, [search]);

  const catalog = useProductCatalog(page, PAGE_SIZE, appliedQ, tag, "MERGED");
  const variantsQuery = useProductVariants(expanded, "MERGED");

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
          <h1 className="text-xl font-bold text-brand-navy">Giá merge</h1>
          <p className="mt-1 text-sm text-zinc-500">
            Giá đầy đủ đã gộp sẵn (không tách KM/xưởng), định danh theo SKU. Đối soát ưu tiên dùng
            giá này.
          </p>
        </div>
        {isAdmin ? (
          <button
            type="button"
            onClick={() => setImportOpen(true)}
            className="shrink-0 rounded-md bg-brand px-3 py-2 text-sm font-medium text-white hover:bg-brand/90"
          >
            + Import giá đầy đủ
          </button>
        ) : null}
      </div>

      <ProductTabs />

      <ImportMergedDialog open={importOpen} onClose={() => setImportOpen(false)} />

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
      </div>

      {catalog.isLoading ? (
        <p className="text-sm text-zinc-500">Đang tải sản phẩm...</p>
      ) : catalog.isError ? (
        <div className="flex flex-col items-start gap-2 rounded-md bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được danh sách giá merge.</span>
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
          {filtering
            ? "Không tìm thấy sản phẩm khớp bộ lọc."
            : "Chưa có giá merge. Import file giá đầy đủ (nhập date_version)."}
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

          <Pagination
            page={page}
            totalPages={totalPages}
            totalElements={data.totalElements}
            onPageChange={goPage}
            itemLabel="sản phẩm"
          />
        </>
      )}
    </div>
  );
}
