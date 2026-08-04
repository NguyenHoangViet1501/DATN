"use client";

import { useEffect, useMemo, useState } from "react";
import { ChevronLeft, ChevronRight, Package, Plus, Sparkles, Upload } from "lucide-react";
import { AutoProductUpdateDialog } from "@/components/product/AutoProductUpdateDialog";
import { ImportPriceSheetDialog } from "@/components/product/ImportPriceSheetDialog";
import { ImportProductUpdateDialog } from "@/components/product/ImportProductUpdateDialog";
import { ImportTier6Dialog } from "@/components/product/ImportTier6Dialog";
import { ProductCatalogTable } from "@/components/product/ProductCatalogTable";
import { ProductFilterBar } from "@/components/product/ProductFilterBar";
import { ProductTabs } from "@/components/product/ProductTabs";
import { Button } from "@/components/ui/Button";
import { useLocations } from "@/features/location/hooks/use-locations";
import {
  useProductCatalog,
  useProductVariants,
  type VariantRowKey,
} from "@/features/product/hooks/use-products";

const PAGE_SIZE = 20;

export default function ProductsPage() {
  const [page, setPage] = useState(0);
  const [expanded, setExpanded] = useState<VariantRowKey | null>(null);
  const [search, setSearch] = useState("");
  const [appliedQ, setAppliedQ] = useState("");
  const [tag, setTag] = useState("");
  const [date, setDate] = useState("");

  const [importOpen, setImportOpen] = useState(false);
  const [tier6Open, setTier6Open] = useState(false);
  const [updateOpen, setUpdateOpen] = useState(false);
  const [autoUpdateOpen, setAutoUpdateOpen] = useState(false);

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
            <h1 className="text-2xl font-bold tracking-tight text-brand-navy">Danh sách sản phẩm</h1>
            {data ? (
              <span className="inline-flex items-center gap-1 rounded-full bg-orange-50 px-2.5 py-0.5 text-xs font-semibold text-brand border border-orange-200">
                <Package className="h-3 w-3" />
                {data.totalElements} sản phẩm
              </span>
            ) : null}
          </div>
          <p className="mt-1 text-sm text-zinc-500">
            Quản lý bảng giá &amp; phí shipping theo bảng giá xưởng đã import. Bấm 1 dòng để xem chi tiết SKU.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2 shrink-0">
          <Button
            variant="outline"
            leftIcon={<Plus className="h-4 w-4 text-brand" />}
            onClick={() => setTier6Open(true)}
          >
            Import giá Tier 6
          </Button>
          <Button
            variant="outline"
            leftIcon={<Plus className="h-4 w-4 text-zinc-600" />}
            onClick={() => setUpdateOpen(true)}
          >
            Update sản phẩm
          </Button>
          <Button
            variant="secondary"
            leftIcon={<Sparkles className="h-4 w-4 text-yellow-400" />}
            onClick={() => setAutoUpdateOpen(true)}
          >
            Tự động cập nhật
          </Button>
          <Button
            variant="primary"
            leftIcon={<Upload className="h-4 w-4" />}
            onClick={() => setImportOpen(true)}
          >
            Import bảng giá
          </Button>
        </div>
      </div>

      <ProductTabs />

      <ImportPriceSheetDialog open={importOpen} onClose={() => setImportOpen(false)} />
      <ImportTier6Dialog open={tier6Open} onClose={() => setTier6Open(false)} />
      <ImportProductUpdateDialog open={updateOpen} onClose={() => setUpdateOpen(false)} />
      <AutoProductUpdateDialog open={autoUpdateOpen} onClose={() => setAutoUpdateOpen(false)} />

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

          <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between text-xs text-zinc-500">
            <span>
              Hiển thị trang <strong className="font-semibold text-zinc-800">{page + 1}</strong> /{" "}
              <strong className="font-semibold text-zinc-800">{Math.max(totalPages, 1)}</strong> · Tổng số{" "}
              <strong className="font-semibold text-zinc-800">{data.totalElements}</strong> sản phẩm
            </span>
            <div className="flex items-center gap-2">
              <Button
                variant="outline"
                size="sm"
                leftIcon={<ChevronLeft className="h-4 w-4" />}
                onClick={() => goPage(page - 1)}
                disabled={page <= 0}
              >
                Trang trước
              </Button>
              <Button
                variant="outline"
                size="sm"
                rightIcon={<ChevronRight className="h-4 w-4" />}
                onClick={() => goPage(page + 1)}
                disabled={page + 1 >= totalPages}
              >
                Trang sau
              </Button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
