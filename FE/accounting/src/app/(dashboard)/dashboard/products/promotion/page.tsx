"use client";

import { useEffect, useMemo, useState } from "react";
import { Flame, Upload } from "lucide-react";
import { useIsAdmin } from "@/stores/auth-store";
import { ImportPriceSheetDialog } from "@/components/product/ImportPriceSheetDialog";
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

export default function PromotionProductsPage() {
  const [page, setPage] = useState(0);
  // Import / cập nhật giá chỉ dành cho quản trị viên — BE chặn bằng @PreAuthorize.
  // Xem danh mục, lọc, tìm kiếm thì cả hai vai trò dùng chung.
  const isAdmin = useIsAdmin();
  const [expanded, setExpanded] = useState<VariantRowKey | null>(null);
  const [search, setSearch] = useState("");
  const [appliedQ, setAppliedQ] = useState("");
  const [tag, setTag] = useState("");
  // Giá KM giờ có nhiều ĐỢT (mỗi lần import CTKM là một cửa sổ) → xem bảng giá theo NGÀY như tab giá
  // xưởng. Rỗng = hôm nay. BE chọn đợt bằng cùng thuật toán mà đối soát dùng.
  const [date, setDate] = useState("");
  const [importOpen, setImportOpen] = useState(false);

  useEffect(() => {
    const timer = setTimeout(() => {
      setAppliedQ(search.trim());
      setPage(0);
      setExpanded(null);
    }, 300);
    return () => clearTimeout(timer);
  }, [search]);

  const catalog = useProductCatalog(page, PAGE_SIZE, appliedQ, tag, "PROMOTION", date);
  const variantsQuery = useProductVariants(expanded, "PROMOTION", date);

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
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <div className="flex items-center gap-2">
            <h1 className="text-2xl font-bold tracking-tight text-brand-navy">
              Sản phẩm khuyến mãi
            </h1>
            {data ? (
              <span className="inline-flex items-center gap-1 rounded-full bg-red-50 px-2.5 py-0.5 text-xs font-semibold text-red-600 border border-red-200">
                <Flame className="h-3.5 w-3.5 text-red-500" />
                {data.totalElements} sản phẩm KM
              </span>
            ) : null}
          </div>
          <p className="mt-1 text-sm text-zinc-500">
            Danh sách các sản phẩm đang áp dụng chương trình giá khuyến mãi (Source = PROMOTION).
          </p>
        </div>
        {isAdmin ? (
          <Button
            variant="primary"
            leftIcon={<Upload className="h-4 w-4" />}
            onClick={() => setImportOpen(true)}
          >
            Nhập giá khuyến mãi
          </Button>
        ) : null}
      </div>

      <ProductTabs />

      <ImportPriceSheetDialog
        open={importOpen}
        onClose={() => setImportOpen(false)}
        defaultSource="PROMOTION"
      />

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
          Đang tải danh sách sản phẩm khuyến mãi...
        </div>
      ) : catalog.isError ? (
        <div className="flex flex-col items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được danh sách sản phẩm khuyến mãi.</span>
          <Button variant="outline" size="sm" onClick={() => void catalog.refetch()}>
            Thử lại
          </Button>
        </div>
      ) : !data || data.items.length === 0 ? (
        <div className="flex h-32 flex-col items-center justify-center gap-2 rounded-xl border border-dashed border-zinc-200 p-6 text-center text-sm text-zinc-500">
          <p>
            {filtering
              ? "Không tìm thấy sản phẩm khớp bộ lọc."
              : "Chưa có sản phẩm khuyến mãi nào. Hãy nhập file CTKM."}
          </p>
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
            showApplyWindow
          />

          <Pagination
            page={page}
            totalPages={totalPages}
            totalElements={data.totalElements}
            onPageChange={goPage}
            itemLabel="sản phẩm KM"
          />
        </div>
      )}
    </div>
  );
}
