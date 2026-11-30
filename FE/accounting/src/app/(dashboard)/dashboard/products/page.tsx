"use client";

import { useEffect, useMemo, useState } from "react";
import { Package, RefreshCw } from "lucide-react";
import { useIsAdmin } from "@/stores/auth-store";
import { ProductDataUpdateDialog } from "@/components/product/ProductDataUpdateDialog";
import { ProductCatalogTable } from "@/components/product/ProductCatalogTable";
import { ProductFilterBar } from "@/components/product/ProductFilterBar";
import { ProductTabs } from "@/components/product/ProductTabs";
import { Button } from "@/components/ui/Button";
import { Pagination } from "@/components/ui/Pagination";
import { useLocations } from "@/features/location/hooks/use-locations";
import {
  useProductCatalog,
  useProductVariants,
  type VariantRowKey,
} from "@/features/product/hooks/use-products";

const PAGE_SIZE = 20;

export default function ProductsPage() {
  const [page, setPage] = useState(0);
  // Import / cập nhật giá chỉ dành cho quản trị viên — BE chặn bằng @PreAuthorize.
  // Xem danh mục, lọc, tìm kiếm thì cả hai vai trò dùng chung.
  const isAdmin = useIsAdmin();
  const [expanded, setExpanded] = useState<VariantRowKey | null>(null);
  const [search, setSearch] = useState("");
  const [appliedQ, setAppliedQ] = useState("");
  const [tag, setTag] = useState("");
  const [date, setDate] = useState("");

  const [updateOpen, setUpdateOpen] = useState(false);

  useEffect(() => {
    const timer = setTimeout(() => {
      setAppliedQ(search.trim());
      setPage(0);
      setExpanded(null);
    }, 300);
    return () => clearTimeout(timer);
  }, [search]);

  const catalog = useProductCatalog(page, PAGE_SIZE, appliedQ, tag, "FACTORY", date);
  const variantsQuery = useProductVariants(expanded, "FACTORY", date);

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
    <div className="flex flex-col gap-5">
      <div className="flex flex-col gap-3 lg:flex-row lg:items-center lg:justify-between">
        <div>
          <div className="flex items-center gap-2">
            <h1 className="text-2xl font-bold tracking-tight text-brand-navy">
              Danh sách sản phẩm
            </h1>
            {data ? (
              <span className="inline-flex items-center gap-1 rounded-full bg-orange-50 px-2.5 py-0.5 text-xs font-semibold text-brand border border-orange-200">
                <Package className="h-3 w-3" />
                {data.totalElements} sản phẩm
              </span>
            ) : null}
          </div>
          <p className="mt-1 text-sm text-zinc-500">
            Quản lý bảng giá &amp; phí shipping theo bảng giá xưởng đã nhập. Bấm 1 dòng để xem chi
            tiết SKU.
          </p>
        </div>

        {isAdmin ? (
          <Button
            variant="primary"
            className="shrink-0"
            leftIcon={<RefreshCw className="h-4 w-4" />}
            onClick={() => setUpdateOpen(true)}
          >
            Cập nhật sản phẩm &amp; giá
          </Button>
        ) : null}
      </div>

      <ProductTabs />

      <ProductDataUpdateDialog open={updateOpen} onClose={() => setUpdateOpen(false)} />

      <ProductFilterBar
        search={search}
        onSearchChange={setSearch}
        tag={tag}
        onTagChange={onTagChange}
        tags={tags}
        date={date}
        onDateChange={(val) => {
          setDate(val);
          setPage(0);
          setExpanded(null);
        }}
      />

      {catalog.isLoading ? (
        <div className="flex h-32 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
          Đang tải danh sách sản phẩm...
        </div>
      ) : catalog.isError ? (
        <div className="flex flex-col items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được danh sách sản phẩm.</span>
          <Button variant="outline" size="sm" onClick={() => void catalog.refetch()}>
            Thử lại
          </Button>
        </div>
      ) : !data || data.items.length === 0 ? (
        <div className="flex h-32 flex-col items-center justify-center gap-2 rounded-xl border border-dashed border-zinc-200 p-6 text-center text-sm text-zinc-500">
          <p>{filtering ? "Không tìm thấy sản phẩm nào khớp bộ lọc." : "Chưa có sản phẩm nào."}</p>
        </div>
      ) : (
        <div className="flex flex-col gap-4">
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
        </div>
      )}
    </div>
  );
}
